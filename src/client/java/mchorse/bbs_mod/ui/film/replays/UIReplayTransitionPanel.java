package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.network.FilmSyncClient;
import mchorse.bbs_mod.network.StudioLocks;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.film.IFilmDetailsTool;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import mchorse.bbs_mod.ui.framework.elements.utils.UILabel;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.context.DisabledContextAction;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;

import java.util.function.Consumer;

public final class UIReplayTransitionPanel extends UIElement implements IFilmDetailsTool
{
    private final UIFilmPanel panel;
    private final Film film;
    private final Replay source;
    private final Consumer<Replay> applied;
    private final UITrackpad exit;
    private final UITrackpad entry;
    private final UITrackpad duration;
    private final UIButton targetButton;
    private final UIButton apply;
    private final UIToggle smooth;
    private final UIToggle align;
    private final UILabel compatibility;
    private final UILabel originals;
    private Replay target;
    private ReplayTransition.Plan plan;
    private StubEntity previewEntity;

    public UIReplayTransitionPanel(UIFilmPanel panel, Replay source, Consumer<Replay> applied)
    {
        this.panel = panel;
        this.film = panel.getData();
        this.source = source;
        this.applied = applied;
        this.mouseEventPropagataion(EventPropagation.BLOCK_INSIDE);

        this.targetButton = new UIButton(UIKeys.FILM_TRANSITION_SELECT, (button) -> this.openTargets(button.getContext()));
        this.exit = new UITrackpad((value) -> this.refresh(true)).limit(0D, Math.max(0D, source.getLastKeyframeTick() / 20D)).increment(0.05D);
        this.entry = new UITrackpad((value) -> this.refresh(true)).limit(0D, 0D).increment(0.05D);
        this.duration = new UITrackpad((value) -> this.refresh(true)).limit(0.05D, 10D).increment(0.05D);
        this.exit.setValue(source.getLastKeyframeTick() / 20D);
        this.entry.setValue(0D);
        this.duration.setValue(1D);
        this.smooth = new UIToggle(UIKeys.FILM_TRANSITION_SMOOTH, true, (button) -> this.refresh(false));
        this.align = new UIToggle(UIKeys.FILM_TRANSITION_ALIGN, true, (button) -> this.refresh(false));
        this.apply = new UIButton(UIKeys.FILM_TRANSITION_APPLY, (button) -> this.apply(button.getContext())).primary();
        this.apply.setEnabled(false);
        this.compatibility = UI.label(UIKeys.FILM_TRANSITION_NO_TARGET);
        this.originals = UI.label(UIKeys.FILM_TRANSITION_ORIGINALS);

        UIButton cancel = new UIButton(UIKeys.FILM_TRANSITION_CANCEL, (button) -> this.removeFromParent());

        this.add(UI.scrollView(6, 8,
            UI.label(UIKeys.FILM_TRANSITION_CREATE),
            UI.label(UIKeys.FILM_TRANSITION_SOURCE.format(source.getName())),
            UI.label(UIKeys.FILM_TRANSITION_TARGET), this.targetButton,
            UI.label(UIKeys.FILM_TRANSITION_EXIT), this.exit,
            UI.label(UIKeys.FILM_TRANSITION_ENTRY), this.entry,
            UI.label(UIKeys.FILM_TRANSITION_DURATION), this.duration,
            this.smooth, this.align, this.compatibility, UI.label(UIKeys.FILM_TRANSITION_PREVIEW),
            UI.label(UIKeys.FILM_TRANSITION_EQUIPMENT), UI.label(UIKeys.FILM_TRANSITION_ACTIONS), this.originals,
            UI.row(cancel, this.apply).h(20)).full(this));

        this.film.replays.getList().stream().filter(this::canTarget)
            .findFirst().ifPresent(this::select);
    }

    public static boolean isAvailable(UIFilmPanel panel)
    {
        return panel.getData() != null && !panel.isRecording() && !panel.isFilmReadOnly()
            && !panel.getSceneWarp().isActive() && !panel.recorder.isExporting()
            && (!StudioLocks.isShared() || StudioLocks.canWrite() && FilmSyncClient.isActive(panel.getData().getId()));
    }

    private boolean canTarget(Replay candidate)
    {
        return ReplayTransition.compatible(this.source, candidate) && this.hasAccess(candidate)
            && ReplayTransitionContinuity.anchorsResolved(this.film, this.source, candidate);
    }

    private boolean hasAccess(Replay replay)
    {
        int local = this.film.replays.getList().indexOf(replay);

        if (!StudioLocks.isShared())
        {
            return local >= 0;
        }

        int server = FilmSyncClient.toServer(this.film, local);

        return server >= 0 && StudioLocks.busy(this.film.getId(), server) == null;
    }

    private boolean canUse()
    {
        return this.getParent() == this.panel.editArea && this.film == this.panel.getData()
            && isAvailable(this.panel) && !BBSModClient.getVideoRecorder().isRecording()
            && this.film.replays.getList().stream().anyMatch(replay -> replay == this.source)
            && this.target != null && this.film.replays.getList().stream().anyMatch(replay -> replay == this.target)
            && this.hasAccess(this.source) && this.hasAccess(this.target)
            && ReplayTransition.supports(this.source) && ReplayTransition.supports(this.target);
    }

    public ReplayTransition.Plan preview()
    {
        return this.plan != null && this.canBeSeen() && this.canUse() ? this.plan : null;
    }

    public StubEntity previewEntity()
    {
        if (this.previewEntity == null)
        {
            this.previewEntity = new StubEntity(MinecraftClient.getInstance().world);
            this.previewEntity.setForm(FormUtils.copy(this.source.form.get()));
        }

        return this.previewEntity;
    }

    private void openTargets(UIContext context)
    {
        context.replaceContextMenu(menu ->
        {
            for (Replay replay : this.film.replays.getList())
            {
                if (replay == this.source || !replay.enabled.get())
                {
                    continue;
                }

                IKey name = IKey.constant(replay.getName());

                if (this.canTarget(replay))
                {
                    menu.action(Icons.POINTER, name, replay == this.target, () -> this.select(replay));
                }
                else
                {
                    menu.action(new DisabledContextAction(Icons.POINTER, name));
                }
            }
        });
    }

    private void select(Replay target)
    {
        this.target = target;
        this.targetButton.label = IKey.constant(target.getName());
        this.entry.limit(0D, Math.max(0D, target.getLastKeyframeTick() / 20D)).setValue(0D);
        this.refresh(true);
    }

    private void refresh(boolean seek)
    {
        if (this.target == null || !this.canTarget(this.target))
        {
            this.plan = null;
            this.apply.setEnabled(false);
            this.compatibility.label = UIKeys.FILM_TRANSITION_NO_TARGET;

            return;
        }

        float exit = (float) (this.exit.getValue() * 20D);
        float entry = (float) (this.entry.getValue() * 20D);
        float duration = (float) (this.duration.getValue() * 20D);

        this.plan = new ReplayTransition.Plan(this.source, this.target, exit, entry, duration,
            this.smooth.getValue(), this.align.getValue(), MinecraftClient.getInstance().world);
        this.apply.setEnabled(this.plan.canBake());
        this.align.setEnabled(!this.plan.isAnchored());
        this.compatibility.label = this.plan.isPartialRig() ? UIKeys.FILM_TRANSITION_PARTIAL
            : this.plan.isAnchored() ? UIKeys.FILM_TRANSITION_ANCHORED : UIKeys.FILM_TRANSITION_MATCH;
        this.originals.label = this.keepOriginals() ? UIKeys.FILM_TRANSITION_DRAFT : UIKeys.FILM_TRANSITION_ORIGINALS;

        if (seek && this.hasParent())
        {
            this.panel.stopPlayback();
            this.panel.setCursor(exit + duration / 2F);
        }
    }

    private boolean keepOriginals()
    {
        return StudioLocks.isShared() || ReplayTransitionContinuity.hasDependents(this.film, this.source, this.target);
    }

    public void seekPreview()
    {
        if (this.plan != null)
        {
            this.panel.stopPlayback();
            this.panel.setCursor(this.plan.exit + this.plan.duration / 2F);
        }
    }

    private void apply(UIContext context)
    {
        if (!this.canUse())
        {
            context.notifyError(UIKeys.FILM_TRANSITION_UNAVAILABLE);

            return;
        }

        this.refresh(false);

        if (this.plan == null || !this.plan.canBake())
        {
            context.notifyError(UIKeys.FILM_TRANSITION_UNAVAILABLE);

            return;
        }

        Replay output = new Replay("");

        boolean keepOriginals = this.keepOriginals();

        this.plan.bake(output, UIKeys.FILM_TRANSITION_RESULT.format(this.source.getName(), this.target.getName()).get());
        output.enabled.set(!keepOriginals);
        this.panel.flushUndo();
        this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();

        BaseValue.edit(this.film.replays, (replays) ->
        {
            replays.add(output);

            if (!keepOriginals)
            {
                this.source.enabled.set(false);
                this.target.enabled.set(false);
            }
        });

        this.panel.flushUndo();
        this.panel.getUndoHandler().getUndoManager().markLastUndoNoMerging();
        this.removeFromParent();
        this.applied.accept(output);
    }

    @Override
    public void closeTool()
    {
        this.removeFromParent();
    }

    @Override
    public void render(UIContext context)
    {
        if (this.film != this.panel.getData())
        {
            this.removeFromParent();

            return;
        }

        context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.deepSurface());
        super.render(context);
    }
}
