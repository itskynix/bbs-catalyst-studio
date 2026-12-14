package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.utils.TimeUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.Recorder;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayRange;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.ClientNetwork;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IFilmDetailsTool;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import org.joml.Vector2i;

public final class UIRangeRecording extends UIElement implements IFilmDetailsTool
{
    private static final int MIN_PREROLL = 20;

    private static int sequence;
    private final UIFilmPanel panel;
    private final Film film;
    private final Replay source;
    private final UITrackpad entry;
    private final UITrackpad exit;
    private final UILabel status;
    private final UILabel durationLabel;
    private int displayedTicks = -1;
    private final UIButton record;
    private final UIButton apply;
    private final UIButton previewEntry;
    private final UIButton previewExit;
    private int token;
    private int previewTick = -1;
    private int previewEnd;
    private BaseType original;
    private Recorder capture;
    private Replay draft;
    private boolean waiting;
    private int replyTicks;
    private int preroll;

    public static IKey key(String id)
    {
        return L10n.lang("bbs.ui.film.range." + id);
    }

    public static void open(UIFilmPanel panel)
    {
        Replay replay = panel.replayEditor.getReplay();

        if (replay == null || panel.getData() == null)
        {
            return;
        }

        if (panel.rangeRecording != null)
        {
            panel.rangeRecording.closePanel();
        }

        panel.showPanel(panel.replayEditor);
        panel.rangeRecording = new UIRangeRecording(panel, replay);
        panel.rangeRecording.attach();
    }

    private UIRangeRecording(UIFilmPanel panel, Replay source)
    {
        this.panel = panel;
        this.film = panel.getData();
        this.source = source;
        int duration = this.film.calculateDuration();
        Vector2i loop = panel.getLoopingRange();
        int start = loop.x >= 0 && loop.y > loop.x ? loop.x : Math.min(panel.getCursor(), Math.max(0, duration - 1));
        int end = loop.x >= 0 && loop.y > loop.x ? loop.y : Math.min(duration, start + 80);
        this.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);
        this.entry = new UITrackpad(null).limit(0D, duration / 20D).increment(0.05D);
        this.exit = new UITrackpad(null).limit(0D, duration / 20D).increment(0.05D);
        this.entry.setValue(start / 20D);
        this.exit.setValue(end / 20D);
        this.status = UI.label(key("drag"));
        this.durationLabel = UI.label(IKey.EMPTY);
        this.status.tooltip(() -> this.status.label.get());
        this.record = new UIButton(key("record"), b -> this.record());
        this.apply = new UIButton(key("apply"), b -> this.apply()).primary();
        this.previewEntry = new UIButton(key("preview_entry"), b -> this.play(this.start()));
        this.previewExit = new UIButton(key("preview_exit"), b -> this.play(this.end()));
        this.add(UI.scrollView(6, 8, UI.label(key("title")), UI.label(IKey.raw(source.getName())),
            UI.label(key("entry")), this.entry, UI.label(key("exit")), this.exit, this.durationLabel, new UIText(key("preroll_hint")).padding(0, 0).lineHeight(10).color(Colors.LIGHTEST_GRAY, false), this.record,
            UI.row(this.previewEntry, this.previewExit).h(20), this.status,
            UI.row(new UIButton(UIKeys.FILM_TRANSITION_CANCEL, b -> this.closePanel()), this.apply).h(20)).full(this));
        this.controls();
    }

    private void attach()
    {
        this.panel.showDetailsTool(this);
    }

    @Override
    public void closeTool()
    {
        this.closePanel();
    }

    private void controls()
    {
        this.entry.setEnabled(!this.waiting && this.draft == null);
        this.exit.setEnabled(!this.waiting && this.draft == null);
        this.record.setEnabled(!this.waiting);
        this.record.label = key(this.draft == null ? "record" : "retry");
        this.previewEntry.setEnabled(this.draft != null);
        this.previewExit.setEnabled(this.draft != null);
        this.apply.setEnabled(this.draft != null);
    }

    public boolean selecting()
    {
        return !this.waiting && this.draft == null && this.hasParent() && this.canBeSeen();
    }

    public void select(int first, int last)
    {
        this.entry.setValue(Math.min(first, last) / 20D);
        this.exit.setValue(Math.max(first, last) / 20D);
    }

    public int start()
    {
        return (int) Math.round(this.entry.getValue() * 20D);
    }

    public int end()
    {
        return (int) Math.round(this.exit.getValue() * 20D);
    }

    public int token()
    {
        return this.token;
    }

    private boolean available()
    {
        int index = CollectionUtils.getIndex(this.film.replays.getList(), this.source);
        return this.panel.getData() == this.film && index >= 0 && this.panel.replayEditor.getReplay() == this.source
            && UIReplayTransitionPanel.isAvailable(this.panel) && this.source.looping.get() <= 0 && !this.source.relative.get()
            && ClientNetwork.isIsBBSModOnServer() && ClientNetwork.rangeRecordingSupported
            && StudioLocks.busy(this.film.getId(), FilmSyncClient.toServer(this.film, index)) == null;
    }

    private void record()
    {
        int start = this.start();
        int end = this.end();

        if (!this.available() || BBSModClient.getFilms().getRecorder() != null)
        {
            this.status.label = key("unavailable");
            return;
        }

        if (start < 0 || end <= start || end > this.film.calculateDuration())
        {
            this.status.label = key("invalid");
            return;
        }

        if (ReplayRange.crossesAction(this.source.actions, start, end))
        {
            this.status.label = key("action");
            return;
        }

        this.previewTick = -1;
        this.preroll = Math.min(start, Math.max(MIN_PREROLL, TimeUtils.toTick(BBSSettings.recordingCountdown.get())));
        this.original = this.source.toData();
        this.draft = null;
        this.capture = null;
        sequence = sequence == Integer.MAX_VALUE ? 1 : sequence + 1;
        this.token = sequence;
        this.waiting = true;
        this.controls();
        this.panel.stopPlayback();
        this.panel.setCursor(start);
        MinecraftClient.getInstance().setScreen(null);
        Film scene = new Film();
        scene.fromData(this.film.toData());
        scene.setId(this.film.getId());
        BBSModClient.getFilms().startRecording(scene, CollectionUtils.getIndex(this.film.replays.getList(), this.source), start - this.preroll, true, this);

        if (BBSModClient.getFilms().getRecorder() == null)
        {
            this.finished(null);
        }
    }

    public void finished(Recorder recorder)
    {
        if (this.panel.rangeRecording != this)
        {
            return;
        }

        boolean complete = recorder != null && recorder.getTick() >= this.end() && !recorder.keyframes.x.isEmpty();
        this.capture = complete ? recorder : null;
        this.replyTicks = 0;
        this.waiting = complete;
        this.status.label = key(complete ? "waiting" : "short");

        if (recorder == null || recorder.missedRangeStart())
        {
            this.status.label = key(recorder == null ? "denied" : "mark");
        }
        this.controls();
        if (MinecraftClient.getInstance().currentScreen == null)
        {
            UIScreen.open(BBSModClient.getDashboard());
        }

        if (this.panel.getData() == this.film)
        {
            this.attach();
        }
    }

    public void receiveActions(String filmId, int token, BaseType data)
    {
        if (!this.waiting || this.capture == null || this.token != token || !this.film.getId().equals(filmId))
        {
            return;
        }

        this.waiting = false;
        Clips actions = new Clips("", BBSMod.getFactoryActionClips());

        actions.fromData(data);

        for (Clip clip : actions.get())
        {
            clip.tick.set(clip.tick.get() - this.preroll);
        }

        if (this.current())
        {
            this.draft = ReplayRange.merge(this.source, this.capture.keyframes, actions, this.start(), this.end(), this.film.calculateDuration());
            this.status.label = key(this.draft == null ? "curve" : "ready");
        }
        else
        {
            this.status.label = key("changed");
        }

        this.capture = null;
        this.controls();

        if (MinecraftClient.getInstance().currentScreen == null && this.panel.getData() == this.film)
        {
            UIScreen.open(BBSModClient.getDashboard());
            this.attach();
        }
    }

    private boolean current()
    {
        return this.panel.getData() == this.film && this.film.replays.getById(this.source.getId()) == this.source
            && this.original.equals(this.source.toData());
    }

    public Replay preview(Replay replay)
    {
        return replay == this.source && this.draft != null && this.getParent() == this.panel.editArea && this.canBeSeen()
            && this.panel.replayEditor.getReplay() == replay ? this.draft : replay;
    }

    private void play(int boundary)
    {
        this.panel.stopPlayback();
        this.previewTick = Math.max(0, boundary - 12);
        this.previewEnd = Math.min(this.film.calculateDuration() - 1, boundary + 12);
    }

    public void advance()
    {
        int ticks = Math.max(0, this.end() - this.start());
        if (this.displayedTicks != ticks)
        {
            this.displayedTicks = ticks;
            this.durationLabel.label = key("duration").format(ticks / 20D);
        }

        if (this.panel.getData() != this.film || this.panel.replayEditor.getReplay() != this.source)
        {
            this.closePanel();
        }
        else if (this.waiting && this.capture != null && ++this.replyTicks > 600)
        {
            this.capture = null;
            this.waiting = false;
            this.status.label = key("timeout");
            this.controls();
        }
        else if (this.previewTick >= 0 && this.canBeSeen())
        {
            this.panel.getRunner().setCursor(this.previewTick++);
            if (this.previewTick > this.previewEnd)
            {
                this.previewTick = -1;
            }
        }
    }

    private void apply()
    {
        if (this.draft == null || !this.available() || !this.current())
        {
            this.status.label = key("changed");
            return;
        }

        this.panel.flushUndo();
        BaseValue.edit(this.source, IValueListener.FLAG_UNMERGEABLE, replay ->
        {
            replay.keyframes.fromData(this.draft.keyframes.toData());
            replay.actions.fromData(this.draft.actions.toData());
        });
        this.panel.flushUndo();
        this.panel.sendReplaySync(CollectionUtils.getIndex(this.film.replays.getList(), this.source));
        if (!StudioLocks.isShared())
        {
            this.panel.save();
        }
        this.closePanel();
        this.panel.replayEditor.updateChannelsList();
    }

    @Override
    public void render(UIContext context)
    {
        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.deepSurface());
        super.render(context);
    }

    private void closePanel()
    {
        this.panel.rangeRecording = null;
        this.removeFromParent();
    }
}
