package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.audio.SoundBuffer;
import mchorse.bbs_mod.audio.SoundPlayer;
import mchorse.bbs_mod.bobj.BOBJArmature;
import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.ui.UISettingsOverlayPanel;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIConfirmOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.utils.UIText;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.UIFileDialogs;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.FFMpegUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.pose.Pose;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

public class UIDancePanel extends UIOverlayPanel
{
    private static final int MEGABYTE = 1024 * 1024;
    private static final int MOST_DANCERS = 8;
    private static final double FORMATION_LIMIT = 6D;
    private static final int[] COLORS = {0xFF1FC8E3, 0xFFFF3D81, 0xFFFFB02E, 0xFF37D67A, 0xFFA45CFF, 0xFF4C8DFF, 0xFFFF6B4A, 0xFFD6E35A};
    private static final int IDLE = 0xFF2A3B4F;

    private static File lastVideo;

    private final Film film;
    private final Runnable refresh;
    private final List<Replay> actors = new ArrayList<>();
    private final List<DanceSlot> slots = new ArrayList<>();
    private final Map<Replay, ModelForm> previews = new IdentityHashMap<>();
    private final Map<Replay, Pose> poses = new IdentityHashMap<>();
    private final boolean ffmpeg;

    private final UIDanceVideo video;
    private final UIDanceStage stage;
    private final UIDanceLock lock;
    private final UIElement previewTitle;

    private final UIScrollView settings;
    private final UIElement dancerList;
    private final UIElement manualTools;
    private final UIButton videoButton;
    private final UIButton autoButton;
    private final UIButton manualButton;
    private final UIText help;
    private final UITrackpad from;
    private final UITrackpad length;
    private final UITrackpad tick;
    private final UIToggle onlyNew;
    private final UIButton settingsButton;
    private boolean walking = BBSSettings.danceWalk.get();
    private final UIButton copyButton;
    private final UIIcon playIcon;
    private final UIButton bones;
    private final UIButton speedButton;
    private final UIButton analyse;
    private final UIButton apply;

    private DanceClip clip;
    private SoundPlayer player;
    private DanceJob job;
    private IKey message;

    private double time;
    private long last = System.nanoTime();
    private float speed = 1F;
    private boolean playing;
    private boolean manual;
    private boolean showBones = true;
    private boolean analysed;
    private boolean closed;
    private boolean stale;
    private boolean rangeStale;
    private boolean applied;
    private boolean leaving;
    private boolean asking;
    private boolean partialShown;
    private List<DanceTracker.Sight> sightsCache;
    private int analysedStart;
    private int selected;

    public UIDancePanel(Film film, Replay replay, int cursor, Runnable refresh)
    {
        super(L10n.lang("bbs.ui.video_dance.title"));

        this.film = film;
        this.refresh = refresh;
        this.ffmpeg = FFMpegUtils.checkFFMPEG();
        this.actors.add(replay);
        this.slots.add(new DanceSlot());

        this.video = new UIDanceVideo(this);
        this.stage = new UIDanceStage(this);
        this.lock = new UIDanceLock(this, this::cancelJob);

        this.videoButton = new UIButton(L10n.lang("bbs.ui.video_dance.video"), (b) -> this.pickVideo());
        this.from = new UITrackpad((v) -> this.rangeChanged()).limit(0D, 1200D);
        this.length = new UITrackpad((v) -> this.rangeChanged()).limit(1D, 600D);
        this.tick = new UITrackpad().limit(0D, 1000000D, true);
        this.from.setValue(0D);
        this.length.setValue(10D);
        this.tick.setValue(cursor);

        UIButton setIn = new UIButton(L10n.lang("bbs.ui.video_dance.set_in"), (b) -> this.markIn());
        UIButton setOut = new UIButton(L10n.lang("bbs.ui.video_dance.set_out"), (b) -> this.markOut());

        this.autoButton = new UIButton(L10n.lang("bbs.ui.video_dance.auto"), (b) -> this.setManual(false));
        this.manualButton = new UIButton(L10n.lang("bbs.ui.video_dance.manual"), (b) -> this.setManual(true));
        this.help = new UIText(IKey.raw(""));
        this.dancerList = UI.column(2);

        UIButton add = new UIButton(L10n.lang("bbs.ui.video_dance.add_dancer"), (b) -> this.pickDancer());
        UIButton dropPin = new UIButton(L10n.lang("bbs.ui.video_dance.drop_pin"), (b) -> this.dropPin());
        UIButton clearPins = new UIButton(L10n.lang("bbs.ui.video_dance.clear_pins"), (b) -> this.clearPins());

        this.manualTools = UI.column(2, dropPin, clearPins);

        this.onlyNew = new UIToggle(L10n.lang("bbs.ui.video_dance.only_new"), BBSSettings.danceOnlyNew.get(), (b) -> BBSSettings.danceOnlyNew.set(b.getValue()));
        this.settingsButton = new UIButton(L10n.lang("bbs.ui.video_dance.open_settings"), (b) -> this.openSettings());
        this.settingsButton.h(18);
        this.settingsButton.tooltip(L10n.lang("bbs.ui.video_dance.open_settings_tooltip"));
        this.onlyNew.tooltip(L10n.lang("bbs.ui.video_dance.only_new_tooltip"));
        this.onlyNew.setVisible(false);
        this.copyButton = new UIButton(L10n.lang("bbs.ui.video_dance.copy_script"), (b) -> this.copyScript());
        this.copyButton.h(18);
        this.copyButton.tooltip(L10n.lang("bbs.ui.video_dance.copy_script_tooltip"));

        for (UIButton button : new UIButton[] {this.videoButton, setIn, setOut, this.autoButton, this.manualButton, add, dropPin, clearPins})
        {
            button.h(18);
        }

        this.settings = UI.scrollView(4, 6,
            section("bbs.ui.video_dance.section.video"),
            this.videoButton,
            UI.label(L10n.lang("bbs.ui.video_dance.from")),
            this.from,
            UI.label(L10n.lang("bbs.ui.video_dance.length")),
            this.length,
            UI.row(2, setIn, setOut),
            UI.label(L10n.lang("bbs.ui.video_dance.tick")),
            this.tick,
            section("bbs.ui.video_dance.section.tracking"),
            UI.row(0, this.autoButton, this.manualButton),
            this.help,
            section("bbs.ui.video_dance.dancers"),
            this.dancerList,
            add,
            this.onlyNew,
            this.manualTools,
            section("bbs.ui.video_dance.section.options"),
            this.settingsButton,
            section("bbs.ui.video_dance.section.export"),
            this.copyButton
        );
        this.settings.relative(this.content).xy(2, 2).w(154).h(1F, -4);

        UIElement videoHeader = header("bbs.ui.video_dance.section.video");
        UIElement previewHeader = new UIElement();

        this.previewTitle = header("bbs.ui.video_dance.preview");
        this.previewTitle.relative(previewHeader).wh(1F, 1F);
        previewHeader.add(this.previewTitle);

        videoHeader.relative(this.content).xy(160, 4).w(0.5F, -83).h(14);
        previewHeader.relative(this.content).x(0.5F, 81).y(4).w(0.5F, -85).h(14);
        this.video.relative(this.content).xy(160, 18).w(0.5F, -83).h(1F, -160);
        this.stage.relative(this.content).x(0.5F, 81).y(18).w(0.5F, -85).h(1F, -160);

        this.bones = new UIButton(L10n.lang("bbs.ui.video_dance.bones"), (b) -> this.toggleBones());
        this.bones.relative(videoHeader).x(1F, -62).y(0).wh(62, 14);

        UIButton front = new UIButton(L10n.lang("bbs.ui.video_dance.view_front"), (b) -> this.stage.look(0F));
        UIButton side = new UIButton(L10n.lang("bbs.ui.video_dance.view_side"), (b) -> this.stage.look(90F));

        front.relative(previewHeader).x(1F, -106).y(0).wh(64, 14);
        side.relative(previewHeader).x(1F, -40).y(0).wh(40, 14);

        UIElement transport = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UIDancePanel.this.renderTime(context, this.area.x + 134, this.area.y + 5);
                super.render(context);
            }
        };

        transport.relative(this.content).x(160).y(1F, -139).w(1F, -164).h(18);

        UIIcon home = new UIIcon(Icons.SHIFT_BACKWARD, (b) -> this.seek(this.getRangeStart()));
        UIIcon previous = new UIIcon(Icons.FRAME_PREV, (b) -> this.nudge(-1));
        UIIcon next = new UIIcon(Icons.FRAME_NEXT, (b) -> this.nudge(1));
        UIIcon end = new UIIcon(Icons.SHIFT_FORWARD, (b) -> this.seek(this.getRangeEnd() - 1));

        this.playIcon = new UIIcon(Icons.PLAY, (b) -> this.togglePlay());
        this.speedButton = new UIButton(IKey.raw("1x"), (b) -> this.cycleSpeed());

        UIIcon[] icons = {home, previous, this.playIcon, next, end};

        for (int i = 0; i < icons.length; i++)
        {
            icons[i].relative(transport).x(i * 19).y(0).wh(18, 18);
            transport.add(icons[i]);
        }

        this.speedButton.relative(transport).x(98).y(1).wh(30, 16);
        transport.add(this.speedButton);

        UIDanceTimeline timeline = new UIDanceTimeline(this);

        timeline.relative(this.content).x(160).y(1F, -119).w(1F, -164).h(82);

        UIElement status = new UIElement()
        {
            @Override
            public void render(UIContext context)
            {
                UIDancePanel.this.renderStatus(context, this.area.x, this.area.y, this.area.w);
                super.render(context);
            }
        };

        status.relative(this.content).x(160).y(1F, -33).w(1F, -360).h(30);
        this.analyse = new UIButton(L10n.lang("bbs.ui.video_dance.create"), (b) -> this.act());
        this.analyse.relative(this.content).x(1F, -194).y(1F, -28).wh(114, 20);
        this.apply = new UIButton(L10n.lang("bbs.ui.video_dance.apply"), (b) -> this.write());
        this.apply.relative(this.content).x(1F, -76).y(1F, -28).wh(72, 20);
        this.apply.color(0xFF2E9E63);
        this.lock.full(this.content);
        this.lock.setVisible(false);

        this.content.add(this.settings, videoHeader, previewHeader, this.video, this.stage, transport, timeline, status, this.analyse, this.apply);
        videoHeader.add(this.bones);
        previewHeader.add(front, side);
        this.content.add(this.lock);

        this.rebuildDancers();
        this.setManual(false);
        this.stage.look(0F);

        if (lastVideo != null && lastVideo.isFile() && this.ffmpeg)
        {
            this.openVideo(lastVideo);
        }
    }

    @Override
    public int getMinWidth()
    {
        return 560;
    }

    @Override
    public int getMinHeight()
    {
        return 330;
    }

    private static UIElement section(String key)
    {
        return UI.label(L10n.lang(key), 12).labelAnchor(0F, 0.5F).background(() -> BBSSettings.primaryColor(Colors.A50)).marginTop(5);
    }

    private static UIElement header(String key)
    {
        return UI.label(L10n.lang(key), 14).labelAnchor(0F, 0.5F).background(() -> BBSSettings.primaryColor(Colors.A50));
    }

    public int getDancerCount()
    {
        return this.actors.size();
    }

    public int getSelected()
    {
        return this.selected;
    }

    public DanceSlot slot(int index)
    {
        return this.slots.get(index);
    }

    public String name(int index)
    {
        return this.actors.get(index).getName();
    }

    public int color(int index)
    {
        return COLORS[index % COLORS.length];
    }

    public boolean isManual()
    {
        return this.manual;
    }

    public boolean showBones()
    {
        return this.showBones;
    }

    public int getAnalysedStart()
    {
        return this.analysedStart;
    }

    public int getTotalFrames()
    {
        int count = this.clip == null ? 0 : this.clip.getCount();

        return count > 0 ? count : 200;
    }

    public int getRangeStart()
    {
        return Math.max(0, Math.min(this.getTotalFrames() - 1, (int) Math.round(this.from.getValue() * DanceVideo.RATE)));
    }

    public int getRangeEnd()
    {
        int end = this.getRangeStart() + (int) Math.round(this.length.getValue() * DanceVideo.RATE);

        return Math.min(this.getTotalFrames(), end);
    }

    public int getFrame()
    {
        return Math.max(0, Math.min(this.getTotalFrames() - 1, (int) Math.round(this.time * DanceVideo.RATE)));
    }

    public Texture picture()
    {
        return this.clip == null ? null : this.clip.getFrame(this.getFrame());
    }

    public DancePin figure(int index)
    {
        DanceSlot slot = this.slots.get(index);
        int frame = this.getFrame();
        DancePin pin = slot.pins.get(frame);

        if (pin != null)
        {
            return pin.copy();
        }

        int offset = frame - this.analysedStart;

        if (slot.frames != null && offset >= 0 && offset < slot.frames.size() && slot.frames.get(offset).found)
        {
            DanceFrame found = slot.frames.get(offset);
            DancePin figure = new DancePin();

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                figure.x[joint] = found.x[joint] / found.width;
                figure.y[joint] = found.y[joint] / found.height;
                figure.hidden[joint] = joint >= 7 && !found.valid[joint];
            }

            for (int joint = 7; joint <= 10; joint++)
            {
                if (figure.hidden[joint])
                {
                    figure.x[joint] = figure.x[joint - 2] + (joint % 2 == 1 ? -0.012F : 0.012F);
                    figure.y[joint] = Math.min(joint <= 8 ? 0.93F : 0.98F, figure.y[joint - 2] + 0.11F);
                }
            }

            return figure;
        }

        if (!this.manual)
        {
            return null;
        }

        DancePin sampled = DanceEdits.sample(slot.pins, frame);

        return sampled != null ? sampled : DancePin.standing((index + 1F) / (this.actors.size() + 1F));
    }

    public void keep(int index, DancePin pin)
    {
        this.applied = false;
        this.slots.get(index).pins.put(this.getFrame(), pin);
    }

    public void edited(int index, boolean whole)
    {
        this.applied = false;

        if (whole && this.analysed)
        {
            this.stale = true;
        }

        this.rebuild(index);
    }

    public void select(int index)
    {
        if (index != this.selected)
        {
            this.selected = index;
            this.rebuildDancers();
        }
    }

    public Form preview(int index)
    {
        Replay actor = this.actors.get(index);
        ModelForm form = this.previews.get(actor);

        if (form == null)
        {
            if (!(FormUtils.copy(actor.form.get()) instanceof ModelForm copy))
            {
                return null;
            }

            form = copy;
            form.poseOverlay.set(new Pose());
            this.previews.put(actor, form);
            this.poses.put(actor, form.pose.get().copy());
        }

        DanceMotion motion = this.slots.get(index).motion;
        int offset = this.getFrame() - this.analysedStart;
        Pose base = this.poses.get(actor);
        boolean moving = motion != null && offset >= 0 && offset < motion.length();

        form.pose.set(moving ? DanceWriter.dancePose(base, motion, offset) : base.copy());

        return form;
    }

    public float progress()
    {
        return this.job == null ? 0F : this.job.getProgress();
    }

    public IKey phase()
    {
        if (this.job == null || this.job.getState() == DanceJob.State.LOADING)
        {
            return L10n.lang("bbs.ui.video_dance.status.loading");
        }

        if (this.job.getProgress() < 0.5F)
        {
            return L10n.lang("bbs.ui.video_dance.status.finding");
        }

        return L10n.lang(this.job.isGpu() ? "bbs.ui.video_dance.status.reading" : "bbs.ui.video_dance.status.reading_cpu");
    }

    public void seek(int frame)
    {
        this.time = Math.max(0, Math.min(this.getTotalFrames() - 1, frame)) / (double) DanceVideo.RATE;
    }

    private void nudge(int frames)
    {
        this.pause();
        this.seek(this.getFrame() + frames);
    }

    public void pause()
    {
        this.playing = false;
    }

    public void togglePlay()
    {
        if (this.clip == null)
        {
            return;
        }

        if (!this.playing && (this.getFrame() >= this.getRangeEnd() - 1 || this.getFrame() < this.getRangeStart()))
        {
            this.seek(this.getRangeStart());
        }

        this.playing = !this.playing;
    }

    private void cycleSpeed()
    {
        this.speed = this.speed == 1F ? 0.5F : this.speed == 0.5F ? 0.25F : 1F;
        this.speedButton.label = IKey.raw(this.speed == 1F ? "1x" : this.speed == 0.5F ? "0.5x" : "0.25x");
    }

    private void toggleBones()
    {
        this.showBones = !this.showBones;
    }

    private void rangeChanged()
    {
        this.rangeStale = true;
        this.changed();
    }

    private boolean partial()
    {
        if (!this.analysed || this.sightsCache == null || this.rangeStale || this.job != null)
        {
            return false;
        }

        boolean any = false;
        boolean fresh = false;

        for (DanceSlot slot : this.slots)
        {
            boolean has = slot.raw != null && !slot.raw.isEmpty();

            any |= has;
            fresh |= !has;
        }

        return any && fresh;
    }

    private boolean pending()
    {
        if (this.applied)
        {
            return false;
        }

        for (DanceSlot slot : this.slots)
        {
            if (slot.raw != null && !slot.raw.isEmpty() || !slot.pins.isEmpty())
            {
                return true;
            }
        }

        return false;
    }

    private void changed()
    {
        if (this.analysed)
        {
            this.stale = true;
        }
    }

    private void markIn()
    {
        double end = this.from.getValue() + this.length.getValue();
        double start = this.getFrame() / (double) DanceVideo.RATE;

        this.from.setValue(start);
        this.length.setValue(Math.max(1D, end - start));
        this.rangeChanged();
    }

    private void markOut()
    {
        this.length.setValue(Math.max(1D, this.getFrame() / (double) DanceVideo.RATE - this.from.getValue()));
        this.rangeChanged();
    }

    private void setManual(boolean manual)
    {
        this.manual = manual;
        this.autoButton.color(manual ? IDLE : BBSSettings.primaryColor(Colors.A100));
        this.manualButton.color(manual ? BBSSettings.primaryColor(Colors.A100) : IDLE);
        this.help.text(L10n.lang(manual ? "bbs.ui.video_dance.manual_help" : "bbs.ui.video_dance.auto_help").get());
        this.manualTools.setVisible(manual);

        if (manual)
        {
            this.showBones = true;
            this.pause();
        }

        this.settings.resize();
    }

    private void dropPin()
    {
        this.slots.get(this.selected).pins.remove(this.getFrame());
        this.rebuild(this.selected);
    }

    private void clearPins()
    {
        for (DanceSlot slot : this.slots)
        {
            slot.pins.clear();
        }

        this.rebuildAll();
    }

    private void openSettings()
    {
        UISettingsOverlayPanel panel = new UISettingsOverlayPanel();

        panel.showCategory("bbs", "video_dance");
        UIOverlay.addOverlay(this.getContext(), panel, 430, 400);
    }

    private void rebuildAll()
    {
        for (int i = 0; i < this.slots.size(); i++)
        {
            this.rebuild(i);
        }
    }

    private void rebuild(int index)
    {
        DanceSlot slot = this.slots.get(index);

        slot.frames = null;
        slot.motion = null;

        if (slot.raw == null || slot.raw.isEmpty())
        {
            return;
        }

        slot.frames = DanceEdits.apply(slot.raw, slot.pins, this.analysedStart);

        Matrix3d[] rest = restRotations(this.actors.get(index));

        if (rest != null)
        {
            slot.motion = DanceRetargeter.retarget(slot.frames, rest, new double[slot.frames.size()], BBSSettings.danceWalk.get());
        }
    }

    private void rebuildDancers()
    {
        this.dancerList.removeAll();

        for (int i = 0; i < this.actors.size(); i++)
        {
            int index = i;
            UIButton name = new UIButton(IKey.raw((i + 1) + ". " + this.name(i)), (b) -> this.select(index));
            UIIcon up = new UIIcon(Icons.ARROW_UP, (b) -> this.moveDancer(index, -1));
            UIIcon down = new UIIcon(Icons.ARROW_DOWN, (b) -> this.moveDancer(index, 1));
            UIIcon remove = new UIIcon(Icons.REMOVE, (b) -> this.removeDancer(index));
            int color = this.color(i);
            boolean on = i == this.selected;
            UIElement row = new UIElement()
            {
                @Override
                public void render(UIContext context)
                {
                    context.batcher.box(this.area.x, this.area.y, this.area.x + 3, this.area.ey(), color);
                    super.render(context);
                }
            };

            name.color(on ? 0xFF17485A : 0xFF142030);
            name.relative(row).x(4).w(1F, -58).h(18);
            up.relative(row).x(1F, -52).wh(17, 18);
            down.relative(row).x(1F, -35).wh(17, 18);
            remove.relative(row).x(1F, -18).wh(18, 18);
            row.h(18);
            row.add(name, up, down, remove);
            this.dancerList.add(row);
        }

        this.settings.resize();
    }

    private void moveDancer(int index, int direction)
    {
        int other = index + direction;

        if (other < 0 || other >= this.actors.size())
        {
            return;
        }

        Collections.swap(this.actors, index, other);
        this.selected = other;
        this.rebuild(index);
        this.rebuild(other);
        this.rebuildDancers();
    }

    private void removeDancer(int index)
    {
        if (this.actors.size() <= 1)
        {
            return;
        }

        this.actors.remove(index);
        this.slots.remove(index);
        this.selected = Math.min(this.selected, this.actors.size() - 1);
        this.rebuildDancers();
        this.stage.look(0F);
    }

    private void pickDancer()
    {
        if (this.actors.size() >= MOST_DANCERS)
        {
            return;
        }

        List<Replay> others = new ArrayList<>();

        for (Replay other : this.film.replays.getList())
        {
            if (!this.actors.contains(other) && restRotations(other) != null)
            {
                others.add(other);
            }
        }

        if (others.isEmpty())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.no_other");

            return;
        }

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Replay other : others)
            {
                menu.action(Icons.ADD, IKey.raw(other.getName()), () ->
                {
                    this.actors.add(other);
                    this.slots.add(new DanceSlot());
                    this.selected = this.actors.size() - 1;
                    this.message = null;
                    this.changed();
                    this.rebuildDancers();
                    this.stage.look(0F);
                });
            }
        });
    }

    private void pickVideo()
    {
        UIFileDialogs.pickFile(
            L10n.lang("bbs.ui.video_dance.video"),
            lastVideo,
            new String[] {"*.mp4", "*.mkv", "*.webm", "*.mov", "*.avi"},
            L10n.lang("bbs.ui.video_dance.video_filter"),
            (file) ->
            {
                if (file == null || this.closed)
                {
                    return;
                }

                if (!this.ffmpeg)
                {
                    this.message = L10n.lang("bbs.ui.video_dance.status.ffmpeg");

                    return;
                }

                this.openVideo(file);
                this.from.setValue(0D);
                this.length.setValue(10D);
            }
        );
    }

    private void openVideo(File file)
    {
        this.closeVideo();

        lastVideo = file;
        this.clip = new DanceClip(file);
        this.videoButton.label = IKey.raw(file.getName());
        this.time = 0D;
        this.playing = false;
        this.analysed = false;
        this.stale = false;
        this.rangeStale = false;
        this.applied = false;
        this.sightsCache = null;
        this.message = null;

        for (DanceSlot slot : this.slots)
        {
            slot.pins.clear();
            slot.raw = null;
            slot.frames = null;
            slot.motion = null;
        }
    }

    private void closeVideo()
    {
        if (this.player != null)
        {
            this.player.stop();
            this.player.delete();
            this.player = null;
        }

        if (this.clip != null)
        {
            this.clip.close();
            this.clip = null;
        }
    }

    private void act()
    {
        if (DanceFiles.isDownloading())
        {
            DanceFiles.cancel();
        }
        else if (!DanceFiles.isSupported())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.windows");
        }
        else if (!DanceFiles.isInstalled())
        {
            this.message = null;
            DanceFiles.install();
        }
        else
        {
            this.analyse();
        }
    }

    private void analyse()
    {
        for (Replay actor : this.actors)
        {
            if (restRotations(actor) == null)
            {
                this.message = L10n.lang("bbs.ui.video_dance.status.model");

                return;
            }
        }

        if (!this.ffmpeg)
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.ffmpeg");

            return;
        }

        if (this.clip == null || this.clip.getCount() == 0)
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.no_video");

            return;
        }

        if (DanceJob.isBusy())
        {
            return;
        }

        int start = this.getRangeStart();
        int limit = this.clip.isFinished() ? this.getRangeEnd() - start : (int) Math.round(this.length.getValue() * DanceVideo.RATE);
        List<TreeMap<Integer, DancePin>> pins = null;

        if (this.manual)
        {
            pins = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                pins.add(new TreeMap<>(slot.pins));
            }
        }

        boolean again = this.onlyNew.getValue() && this.partial();
        List<List<DanceFrame>> kept = null;

        if (again)
        {
            kept = new ArrayList<>();

            for (DanceSlot slot : this.slots)
            {
                kept.add(slot.raw != null && !slot.raw.isEmpty() ? slot.raw : null);
            }
        }

        this.pause();
        this.message = null;
        this.job = new DanceJob(this.clip.getVideo(), start, Math.max(1, limit), this.slots.size(), pins, kept, again ? this.sightsCache : null);
        this.job.start();
        this.lock.setVisible(true);
    }

    private void cancelJob()
    {
        if (this.job != null)
        {
            this.job.cancel();
            this.job = null;
        }

        this.lock.setVisible(false);
    }

    private void updateJob()
    {
        DanceJob.State state = this.job.getState();

        if (state == DanceJob.State.DONE)
        {
            List<List<DanceFrame>> found = this.job.getDancers();

            this.analysedStart = this.job.getStart();
            this.analysed = true;
            this.stale = false;
            this.rangeStale = false;
            this.applied = false;
            this.sightsCache = this.job.getSights();

            for (int i = 0; i < this.slots.size(); i++)
            {
                this.slots.get(i).raw = i < found.size() ? found.get(i) : null;
            }

            this.job = null;
            this.lock.setVisible(false);
            this.rebuildAll();
            this.seek(this.analysedStart);
            this.playing = true;
        }
        else if (state == DanceJob.State.FAILED)
        {
            DanceJob.Failure failure = this.job.getFailure();

            this.job = null;
            this.lock.setVisible(false);
            this.message = switch (failure)
            {
                case JAVA -> L10n.lang("bbs.ui.video_dance.status.failed_java");
                case VIDEO -> L10n.lang("bbs.ui.video_dance.status.failed_video");
                case NOBODY -> L10n.lang("bbs.ui.video_dance.status.failed_nobody");
                default -> L10n.lang("bbs.ui.video_dance.status.failed");
            };
        }
    }

    private void write()
    {
        if (!this.analysed || this.stale || this.job != null)
        {
            return;
        }

        int start = (int) this.tick.getValue();
        Camera view = BBSModClient.getCameraController().camera;
        double x = 0D;
        double z = 0D;

        for (Replay actor : this.actors)
        {
            x += actor.keyframes.x.interpolate((float) start) / this.actors.size();
            z += actor.keyframes.z.interpolate((float) start) / this.actors.size();
        }

        double seen = Math.toDegrees(Math.atan2(-(view.position.x - x), view.position.z - z));
        double facing = BBSSettings.danceFaceCamera.get() ? seen : this.actors.get(0).keyframes.bodyYaw.interpolate((float) start);
        List<List<DanceFrame>> frames = new ArrayList<>();
        List<Vector3d[][]> points = new ArrayList<>();
        int[] missing = new int[1];
        boolean fewer = BBSSettings.danceSimplify.get();
        int[] length = new int[1];
        List<Take> takes = this.compose(start, seen, missing);

        BaseValue.edit(this.film.replays, (replays) ->
        {
            for (Take take : takes)
            {
                ModelForm form = (ModelForm) take.actor.form.get();

                DanceWriter.write(take.actor, form, start, take.motion, fewer);
                frames.add(take.slot.frames);
                points.add(world(take.actor, form, take.motion, start));
                length[0] = Math.max(length[0], take.motion.length());
            }
        });

        boolean filmed = !BBSSettings.danceCamera.get() || this.writeCamera(frames, points, start, facing);

        this.applied = true;

        if (length[0] > 0)
        {
            BaseValue.edit(this.film.camera, (clips) -> DanceWriter.extend(clips, start + length[0], view, L10n.lang("bbs.ui.video_dance.title").get()));

            if (BBSSettings.danceSound.get())
            {
                this.writeSound(start, length[0]);
            }
        }

        this.pause();
        this.message = !filmed
            ? L10n.lang("bbs.ui.video_dance.status.no_camera")
            : missing[0] == 0
                ? L10n.lang("bbs.ui.video_dance.status.done")
                : L10n.lang("bbs.ui.video_dance.status.partial").format(missing[0]);
        this.refresh.run();
    }

    private void writeSound(int start, int duration)
    {
        String base = this.film.getId() == null || this.film.getId().isEmpty() ? "video_dance" : this.film.getId();
        String name = base + "/koreograf_" + System.currentTimeMillis();
        double from = this.getRangeStart() / (double) DanceVideo.RATE;

        if (this.clip.saveSound(new File(BBSMod.getAudioFolder(), name + ".wav"), from, duration / 20D))
        {
            BaseValue.edit(this.film.camera, (clips) -> DanceWriter.writeSound(clips, Link.assets("audio/" + name + ".wav"), start, duration, L10n.lang("bbs.ui.video_dance.title").get()));
        }
    }

    private static class Take
    {
        private final Replay actor;
        private final DanceSlot slot;
        private final DanceMotion motion;

        private Take(Replay actor, DanceSlot slot, DanceMotion motion)
        {
            this.actor = actor;
            this.slot = slot;
            this.motion = motion;
        }
    }

    private List<Take> compose(int start, double seen, int[] missing)
    {
        List<Take> takes = new ArrayList<>();
        List<Matrix3d[]> rests = new ArrayList<>();
        List<double[]> allTurns = new ArrayList<>();

        for (int i = 0; i < this.actors.size(); i++)
        {
            Replay actor = this.actors.get(i);
            DanceSlot slot = this.slots.get(i);
            Matrix3d[] rest = restRotations(actor);
            DanceMotion motion = null;
            double[] turns = null;

            if (slot.frames != null && rest != null)
            {
                turns = new double[slot.frames.size()];

                for (int j = 0; j < turns.length; j++)
                {
                    double yaw = actor.keyframes.bodyYaw.interpolate((float) (start + j));

                    turns[j] = BBSSettings.danceFaceCamera.get() ? Math.toRadians(yaw - seen) : 0D;
                }

                motion = DanceRetargeter.retarget(slot.frames, rest, turns, BBSSettings.danceWalk.get());
            }

            if (motion == null)
            {
                missing[0] += 1;

                continue;
            }

            takes.add(new Take(actor, slot, motion));
            rests.add(rest);
            allTurns.add(turns);
        }

        List<DanceMotion> motions = new ArrayList<>();

        for (Take take : takes)
        {
            motions.add(take.motion);
        }

        double[] centre = formation(motions);

        for (int i = 0; i < takes.size(); i++)
        {
            DanceMotion motion = takes.get(i).motion;

            if (centre != null && !Double.isNaN(motion.originX))
            {
                DanceRetargeter.place(motion, rests.get(i), allTurns.get(i), clamp(motion.originX - centre[0]), clamp(motion.originDistance - centre[1]));
            }
        }

        return takes;
    }

    private void copyScript()
    {
        if (!this.analysed || this.stale || this.job != null)
        {
            return;
        }

        int start = (int) this.tick.getValue();
        Camera view = BBSModClient.getCameraController().camera;
        double x = 0D;
        double z = 0D;

        for (Replay actor : this.actors)
        {
            x += actor.keyframes.x.interpolate((float) start) / this.actors.size();
            z += actor.keyframes.z.interpolate((float) start) / this.actors.size();
        }

        double seen = Math.toDegrees(Math.atan2(-(view.position.x - x), view.position.z - z));
        int[] missing = new int[1];
        List<Take> takes = this.compose(start, seen, missing);

        if (takes.isEmpty())
        {
            this.message = L10n.lang("bbs.ui.video_dance.status.partial").format(missing[0]);

            return;
        }

        StringBuilder out = new StringBuilder();

        out.append("// BBS Koreograf dance copied from a video\n");
        out.append("// Characters: ").append(takes.size()).append(". Ticks start at 0: put the playhead at tick ").append(start).append(" before Apply.\n");

        if (takes.size() == 1)
        {
            out.append("// Applies to the character selected in the film, pick the one you want first.\n");
        }

        out.append("#units=deg\n#mode=absolute\n");

        for (Take take : takes)
        {
            int index = this.film.replays.getList().indexOf(take.actor);

            if (takes.size() > 1)
            {
                out.append("@actor #").append(index).append("\n");
            }

            out.append("// ").append(take.actor.getName()).append("\n");
            DanceScript.write(out, take.motion, BBSSettings.danceSimplify.get());
        }

        Window.setClipboard(out.toString());
        this.message = L10n.lang("bbs.ui.video_dance.status.copied").format(takes.size());
    }

    private static double[] formation(List<DanceMotion> motions)
    {
        double side = 0D;
        double away = 0D;
        int count = 0;

        for (DanceMotion motion : motions)
        {
            if (!Double.isNaN(motion.originX))
            {
                side += motion.originX;
                away += motion.originDistance;
                count += 1;
            }
        }

        return count > 1 ? new double[] {side / count, away / count} : null;
    }

    private static double clamp(double value)
    {
        return Math.max(-FORMATION_LIMIT, Math.min(FORMATION_LIMIT, value));
    }

    private static Vector3d[][] world(Replay actor, ModelForm form, DanceMotion motion, int start)
    {
        Vector3f model = ModelFormRenderer.getModel(form).getScale();
        Vector3f own = form.transform.get().scale;
        Vector3d[][] points = new Vector3d[motion.length()][];

        for (int i = 0; i < motion.length(); i++)
        {
            float tick = start + i;
            double bodyYaw = Math.toRadians(actor.keyframes.bodyYaw.interpolate(tick));
            Vector3d position = new Vector3d(
                actor.keyframes.x.interpolate(tick),
                actor.keyframes.y.interpolate(tick),
                actor.keyframes.z.interpolate(tick)
            );

            points[i] = new Vector3d[motion.points[i].length];

            for (int j = 0; j < points[i].length; j++)
            {
                points[i][j] = new Vector3d(motion.points[i][j])
                    .mul(model.x * own.x, model.y * own.y, model.z * own.z)
                    .rotateY(-bodyYaw)
                    .add(position);
            }
        }

        return points;
    }

    private boolean writeCamera(List<List<DanceFrame>> frames, List<Vector3d[][]> points, int start, double facing)
    {
        if (frames.isEmpty())
        {
            return false;
        }

        List<DanceCameraSolver.Shot> shots = DanceCameraSolver.solve(frames, points.toArray(new Vector3d[0][][]), Math.toRadians(facing));

        if (shots == null)
        {
            return false;
        }

        String name = L10n.lang("bbs.ui.video_dance.title").get();

        BaseValue.edit(this.film.camera, (clips) -> DanceWriter.writeCamera(clips, shots, start, facing, name));

        return true;
    }

    private static Matrix3d[] restRotations(Replay replay)
    {
        if (!(replay.form.get() instanceof ModelForm modelForm))
        {
            return null;
        }

        ModelInstance instance = ModelFormRenderer.getModel(modelForm);

        if (instance == null || !(instance.getModel() instanceof BOBJModel model))
        {
            return null;
        }

        BOBJArmature armature = model.getArmature();
        Matrix3d[] rest = new Matrix3d[DanceMotion.BONES.length];

        for (int i = 0; i < rest.length; i++)
        {
            BOBJBone bone = armature.bones.get(DanceMotion.BONES[i]);

            if (bone == null)
            {
                return null;
            }

            rest[i] = bone.boneMat.get3x3(new Matrix3d());
        }

        return rest;
    }

    private void updatePlayback()
    {
        long now = System.nanoTime();
        double passed = Math.min(0.1D, (now - this.last) / 1.0E9D);

        this.last = now;

        if (this.playing)
        {
            this.time += passed * this.speed;

            if (this.time * DanceVideo.RATE >= this.getRangeEnd() - 0.5D)
            {
                this.seek(this.getRangeStart());
            }
        }

        SoundBuffer sound = this.clip == null ? null : this.clip.getSound();

        if (sound != null && this.player == null)
        {
            this.player = new SoundPlayer(sound).configure2DStereo();
            this.player.setVolume(1F);
        }

        if (this.player == null)
        {
            return;
        }

        if (!this.playing || this.time >= sound.getDuration() - 0.1D)
        {
            if (this.player.isPlaying())
            {
                this.player.pause();
            }

            return;
        }

        this.player.setPitch(this.speed);

        if (!this.player.isPlaying())
        {
            this.player.setPlaybackPosition((float) this.time);
            this.player.play();
        }
        else if (Math.abs(this.player.getPlaybackPosition() - this.time) > 0.15D)
        {
            this.player.setPlaybackPosition((float) this.time);
        }

        this.player.updateRamp();
    }

    private void renderTime(UIContext context, int x, int y)
    {
        String text = String.format(
            Locale.ROOT,
            "%.2f / %.1f  [%.1f - %.1f]",
            this.time,
            this.getTotalFrames() / (double) DanceVideo.RATE,
            this.getRangeStart() / (double) DanceVideo.RATE,
            this.getRangeEnd() / (double) DanceVideo.RATE
        );

        context.batcher.textShadow(text, x, y);
    }

    private void renderStatus(UIContext context, int x, int y, int width)
    {
        IKey text;
        int color = 0xFFAAB6C3;

        if (DanceFiles.isDownloading())
        {
            text = L10n.lang("bbs.ui.video_dance.status.downloading").format(DanceFiles.getDownloaded() / MEGABYTE, DanceFiles.getTotal() / MEGABYTE);

            float done = DanceFiles.getDownloaded() / (float) Math.max(1L, DanceFiles.getTotal());

            context.batcher.box(x, y + 24, x + width - 8, y + 27, Colors.A50);
            context.batcher.box(x, y + 24, x + (width - 8) * Math.min(1F, done), y + 27, BBSSettings.primaryColor(Colors.A100));
        }
        else if (this.message != null)
        {
            text = this.message;
            color = 0xFFFFB02E;
        }
        else if (!DanceFiles.isSupported())
        {
            text = L10n.lang("bbs.ui.video_dance.status.windows");
        }
        else if (DanceFiles.hasFailed())
        {
            text = L10n.lang("bbs.ui.video_dance.status.download_failed");
        }
        else if (!DanceFiles.isInstalled())
        {
            text = L10n.lang("bbs.ui.video_dance.consent").format(DanceFiles.getMissingBytes() / MEGABYTE);
        }
        else if (this.analysed && this.stale)
        {
            text = L10n.lang("bbs.ui.video_dance.status.stale");
            color = 0xFFFFB02E;
        }
        else if (this.analysed)
        {
            text = L10n.lang("bbs.ui.video_dance.status.watch");
            color = 0xFF37D67A;
        }
        else
        {
            text = L10n.lang("bbs.ui.video_dance.status.ready");
        }

        context.batcher.wallText(text.get(), x, y + 2, color, width - 8, 9);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.job == null && !context.isFocused())
        {
            if (context.isPressed(GLFW.GLFW_KEY_SPACE))
            {
                this.togglePlay();

                return true;
            }

            if (context.isPressed(GLFW.GLFW_KEY_LEFT))
            {
                this.nudge(-1);

                return true;
            }

            if (context.isPressed(GLFW.GLFW_KEY_RIGHT))
            {
                this.nudge(1);

                return true;
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void close()
    {
        IKey message = this.job != null
            ? L10n.lang("bbs.ui.video_dance.close_working")
            : this.pending() ? L10n.lang("bbs.ui.video_dance.close_unapplied") : null;

        if (message == null || this.leaving || this.asking || this.getContext() == null)
        {
            super.close();

            return;
        }

        this.asking = true;

        UIConfirmOverlayPanel confirm = new UIConfirmOverlayPanel(L10n.lang("bbs.ui.video_dance.close_title"), message, (yes) ->
        {
            this.asking = false;

            if (yes)
            {
                this.leaving = true;
                this.close();
            }
        });

        UIOverlay.addOverlay(this.getContext(), confirm);
    }

    @Override
    public void onClose()
    {
        this.closed = true;
        this.cancelJob();
        this.closeVideo();
        super.onClose();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.job != null)
        {
            this.updateJob();
        }

        this.updatePlayback();

        String key = this.analysed ? "bbs.ui.video_dance.again" : "bbs.ui.video_dance.create";

        if (DanceFiles.isDownloading())
        {
            key = "bbs.ui.video_dance.cancel";
        }
        else if (DanceFiles.isSupported() && !DanceFiles.isInstalled())
        {
            key = "bbs.ui.video_dance.download";
        }

        this.analyse.label = L10n.lang(key);
        this.apply.setEnabled(this.analysed && !this.stale);
        this.copyButton.setEnabled(this.analysed && !this.stale);

        boolean partial = this.partial();

        if (partial != this.partialShown)
        {
            this.partialShown = partial;
            this.onlyNew.setVisible(partial);
            this.settings.resize();
        }

        if (this.walking != BBSSettings.danceWalk.get())
        {
            this.walking = BBSSettings.danceWalk.get();
            this.rebuildAll();
        }

        if (this.onlyNew.getValue() != BBSSettings.danceOnlyNew.get())
        {
            this.onlyNew.setValue(BBSSettings.danceOnlyNew.get());
        }

        this.playIcon.both(this.playing ? Icons.PAUSE : Icons.PLAY);
        this.bones.color(this.showBones ? 0xFF0F6F82 : IDLE);
        this.previewTitle.setVisible(this.previewTitle.area.w > 180);

        super.render(context);
    }
}
