package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.ui.framework.elements.input.drag.TransformSpace;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.FilmEntityRenderer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.ReplayLookAt;
import mchorse.bbs_mod.film.ReplayCrowdGlanceDriver;
import mchorse.bbs_mod.film.FilmControllerContext;
import mchorse.bbs_mod.film.FilmTarget;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.film.replays.ReplayTransition;
import mchorse.bbs_mod.ui.film.replays.UIReplayTransitionPanel;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.ui.ValueOnionSkin;
import mchorse.bbs_mod.utils.CollectionUtils;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.List;
import java.util.Map;

public class FilmEditorController extends BaseFilmController
{
    public UIFilmController controller;

    private int lastTick;
    private boolean fractionalPreview;
    private ReplayTransition.Plan transitionPreview;

    private Replay rangePreview(Replay replay)
    {
        return this.controller.panel.rangeRecording == null ? replay : this.controller.panel.rangeRecording.preview(replay);
    }

    public FilmEditorController(Film film, UIFilmController controller)
    {
        super(film);

        this.controller = controller;
    }

    @Override
    public Map<String, Integer> getActors()
    {
        return this.controller.getActors();
    }

    @Override
    public int getTick()
    {
        return this.controller.panel.getCursor();
    }

    @Override
    protected void updateEntities(int ticks)
    {
        ticks = this.getTick() + (this.controller.panel.getRunner().isRunning() ? 1 : 0);

        super.updateEntities(ticks);

        this.lastTick = ticks;
    }

    @Override
    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        boolean isPlaying = this.controller.isPlaying();
        boolean isActor = !(entity instanceof MCEntity);

        if (isPlaying && isActor)
        {
            super.updateEntityAndForm(entity, tick);
        }
    }

    @Override
    protected boolean usesTimeWarp()
    {
        return !this.controller.isRecording();
    }

    @Override
    protected void applyReplay(Replay replay, float time, IEntity entity)
    {
        int ticks = (int) Math.floor(time);
        List<String> groups = this.controller.getRecordingGroups();
        boolean isPlaying = this.controller.isPlaying();
        boolean isActor = !(entity instanceof MCEntity);

        if (entity != this.controller.getControlled() || (this.controller.isRecording() && this.controller.getRecordingCountdown() <= 0 && groups != null))
        {
            replay = this.rangePreview(replay);
            replay.keyframes.apply(time, this.sceneStep, entity, entity == this.controller.getControlled() ? groups : null);
            this.applyMtrSync(replay, time, entity, false);
            boolean warped = this.getTimeWarp().isActive();

            ReplayLookAt.apply(replay, this.film, ticks, entity, warped);

            if (warped)
            {
                mchorse.bbs_mod.nav.AiDriver.apply(replay, this.film, time, entity);
            }
            else
            {
                mchorse.bbs_mod.nav.AiDriver.apply(replay, this.film, ticks, entity);
            }

            mchorse.bbs_mod.film.LocomotionSmoother.apply(replay, time, this.getTimeWarp().isActive() ? 17F : 1F, entity);
            ReplayCrowdGlanceDriver.apply(replay, this.film, ticks, entity);
            this.applyActions(replay, time, entity);
        }

        if (entity == this.controller.getControlled() && this.controller.isRecording() && this.controller.panel.getRunner().isRunning())
        {
            replay.keyframes.record(this.controller.panel.getCursor(), entity, groups);
            if (replay.saccadicMovement.get())
            {
                this.controller.recorder.recordSaccade(this.controller.panel.getCursor(), entity.getYaw(), entity.getPitch());
            }
        }

        ticks = this.getTick() + (this.controller.panel.getRunner().isRunning() ? 1 : 0);

        if (!isPlaying && isActor)
        {
            entity.setPrevX(entity.getX());
            entity.setPrevY(entity.getY());
            entity.setPrevZ(entity.getZ());
            entity.setPrevYaw(entity.getYaw());
            entity.setPrevHeadYaw(entity.getHeadYaw());
            entity.setPrevBodyYaw(entity.getBodyYaw());
            entity.snapRest();
            entity.setPrevPitch(entity.getPitch());

            int diff = ticks - this.lastTick;

            while (diff > 0)
            {
                entity.update();

                if (entity.getForm() != null)
                {
                    entity.getForm().update(entity);
                }

                diff -= 1;
            }
        }
    }

    @Override
    protected float getTransition(IEntity entity, float transition)
    {
        boolean current = this.isCurrent(entity) && this.controller.isControlling();

        if (current || this.controller.isPlaying())
        {
            return this.controller.panel.isRunning() ? this.controller.panel.getRunner().getTransition(transition) : transition;
        }

        return this.controller.panel.getRunner().getTransition(0F);
    }

    @Override
    public void startRenderFrame(float transition)
    {
        boolean fractional = this.controller.panel.getRunner().getTransition(0F) != 0F;

        if (this.film != null && !this.controller.isPlaying() && (fractional || this.fractionalPreview))
        {
            List<Replay> replays = this.film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                Replay replay = replays.get(i);
                IEntity entity = this.entities.get(replay.getId());

                if (entity != null && entity != this.controller.getControlled() && this.canUpdate(i, replay, entity, UpdateMode.PROPERTIES))
                {
                    float tick = this.replayTime(replay, this.getTick(), this.getTransition(entity, transition));

                    this.rangePreview(replay).keyframes.apply(tick, entity);
                    this.applyMtrSync(replay, tick, entity, true);
                    entity.setPrevX(entity.getX());
                    entity.setPrevY(entity.getY());
                    entity.setPrevZ(entity.getZ());
                    entity.setPrevYaw(entity.getYaw());
                    entity.setPrevHeadYaw(entity.getHeadYaw());
                    entity.setPrevBodyYaw(entity.getBodyYaw());
                    entity.snapRest();
                    entity.setPrevPitch(entity.getPitch());
                }
            }
        }

        this.fractionalPreview = fractional;
        super.startRenderFrame(transition);
    }

    @Override
    public void render(WorldRenderContext context)
    {
        UIReplayTransitionPanel editor = this.controller.panel.replayEditor.getTransitionPanel();
        this.transitionPreview = editor == null || FormPortals.isPassActive() ? null : editor.preview();

        try
        {
            super.render(context);

            if (this.transitionPreview != null)
            {
                StubEntity preview = editor.previewEntity();
                float tick = this.controller.panel.getReplayCursor(context./*$ wtd*/tickCounter().getTickDelta(true)/**/);

                ReplayTransition.applyPreview(preview, this.transitionPreview, tick);
                FilmEntityRenderer.renderEntity(FilmControllerContext.instance
                    .setup(this.getEntities(), preview, this.transitionPreview.source, context)
                    .transition(0F));
            }
        }
        finally
        {
            this.transitionPreview = null;
        }
    }

    @Override
    protected boolean canUpdate(int i, Replay replay, IEntity entity, UpdateMode updateMode)
    {
        if (updateMode == UpdateMode.RENDER && this.transitionPreview != null
            && (replay == this.transitionPreview.source || replay == this.transitionPreview.target))
        {
            return false;
        }

        if (updateMode == UpdateMode.RENDER && FormPortals.isPassActive() && i != this.exception)
        {
            return true;
        }

        return super.canUpdate(i, replay, entity, updateMode)
            || this.controller.getPovMode() != UIFilmController.CAMERA_MODE_FIRST_PERSON
            || !this.isCurrent(entity)
            || !this.controller.orbit.enabled;
    }

    @Override
    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        if (FormPortals.isPassActive())
        {
            super.renderEntity(context, replay, entity);

            return;
        }

        boolean current = this.isCurrent(entity);

        if (!(this.controller.getPovMode() == UIFilmController.CAMERA_MODE_FIRST_PERSON && current))
        {
            super.renderEntity(context, replay, entity);
        }

        boolean isPlaying = this.controller.isPlaying();
        float scene = this.replayTime(replay, this.getTick(), 0F);
        int ticks = (int) Math.floor(scene);
        ValueOnionSkin onionSkin = this.controller.getOnionSkin();
        BaseValue value = replay.properties.get(onionSkin.group.get());

        if (value == null)
        {
            value = replay.properties.get("pose");
        }

        if (value instanceof KeyframeChannel<?> pose && entity instanceof StubEntity)
        {
            boolean canRender = onionSkin.enabled.get();

            if (!onionSkin.all.get())
            {
                canRender = canRender && current;
            }

            if (canRender)
            {
                KeyframeSegment<?> segment = pose.findSegment(ticks);

                if (segment != null)
                {
                    BBSProfiler.begin(BBSProfiler.Timer.ONION);
                    this.renderOnion(replay, pose.getKeyframes().indexOf(segment.a), -1, pose, onionSkin.preColor.get(), onionSkin.preFrames.get(), context, isPlaying, entity);
                    this.renderOnion(replay, pose.getKeyframes().indexOf(segment.b), 1, pose, onionSkin.postColor.get(), onionSkin.postFrames.get(), context, isPlaying, entity);
                    BBSProfiler.end(BBSProfiler.Timer.ONION);

                    float tick = this.replayTime(replay, this.getTick(), this.getTransition(entity, context./*$ wtd*/tickCounter().getTickDelta(true)/**/));
                    float step = this.getTimeWarp().isActive() ? Math.max(0F, scene - this.replayTime(replay, this.getTick() - 1, 0F)) : 1F;

                    replay.keyframes.apply(isPlaying ? scene : tick, step, entity, null);
                    this.applyMtrSync(replay, tick, entity, true);
                    Form form = entity.getForm();
                    replay.properties.applyProperties(form, tick);

                    RenderFrame.invalidate();

                    if (!isPlaying)
                    {
                        entity.setPrevX(entity.getX());
                        entity.setPrevY(entity.getY());
                        entity.setPrevZ(entity.getZ());
                        entity.setPrevYaw(entity.getYaw());
                        entity.setPrevHeadYaw(entity.getHeadYaw());
                        entity.setPrevBodyYaw(entity.getBodyYaw());
                        entity.snapRest();
                        entity.setPrevPitch(entity.getPitch());
                    }
                }
            }
        }
    }

    private void renderOnion(Replay replay, int index, int direction, KeyframeChannel<?> pose, int color, int frames, WorldRenderContext context, boolean isPlaying, IEntity entity)
    {
        List<? extends Keyframe<?>> keyframes = pose.getKeyframes();
        float alpha = Colors.getA(color);

        for (; CollectionUtils.inRange(keyframes, index) && frames > 0; index += direction)
        {
            Keyframe<?> keyframe = keyframes.get(index);

            if (keyframe.getTick() == this.getTick())
            {
                continue;
            }

            int tick1 = (int) keyframe.getTick();
            replay.keyframes.apply(tick1, entity);
            this.applyMtrSync(replay, tick1, entity, true);
            float tick = (int) keyframe.getTick();
            Form form = entity.getForm();
            replay.properties.applyProperties(form, tick);

            RenderFrame.invalidate();

            FilmEntityRenderer.renderEntity(FilmControllerContext.instance
                .setup(this.getEntities(), entity, replay, context)
                .color(Colors.setA(color, alpha))
                .transition(0F));

            frames -= 1;
            alpha *= alpha;
        }
    }

    @Override
    protected FilmControllerContext getFilmControllerContext(WorldRenderContext context, Replay replay, IEntity entity)
    {
        boolean recording = this.controller.panel.recorder.isRecording() || FormPortals.isPassActive();

        FilmTarget target = this.isCurrent(entity) && !recording
            ? this.controller.getEditTarget()
            : FilmTarget.NONE;

        String aBone2 = replay.axesPreview.get() && !recording ? replay.axesPreviewBone.get() : null;

        return super.getFilmControllerContext(context, replay, entity)
            .transition(this.getTransition(entity, context./*$ wtd*/tickCounter().getTickDelta(true)/**/))
            .gizmoTarget(target)
            .gizmoView(context.matrixStack().peek().getPositionMatrix())
            .gizmoViewportHeight(this.controller.panel.preview.getViewport().h)
            .bone2(aBone2, TransformSpace.LOCAL);
    }

    private boolean isCurrent(IEntity entity)
    {
        return entity == this.controller.getCurrentEntity();
    }
}
