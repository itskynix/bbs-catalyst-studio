package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs.compat.mtr.MtrCompatHelper;
import mchorse.bbs.compat.mtr.MtrConfig;
import mchorse.bbs.compat.mtr.MtrGovernor;
import mchorse.bbs_mod.BBSModClient;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.RainShelters;
import mchorse.bbs_mod.compat.VeloceCompat;
import mchorse.bbs_mod.client.renderer.ItemUseEffects;
import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import mchorse.bbs_mod.client.renderer.ThirdPersonItemUse;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.entity.ActorEntity;
import mchorse.bbs_mod.film.replays.RecordFrame;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayItemUse;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.tracks.AnchorResolver;
import mchorse.bbs_mod.film.replays.tracks.TrackBehaviour;
import mchorse.bbs_mod.film.replays.tracks.TrackBehaviours;
import mchorse.bbs_mod.film.replays.tracks.TrackContext;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.camera.clips.misc.StopMotionClip;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteLayer;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.FormIllusionValues;
import mchorse.bbs_mod.forms.renderers.utils.FormIllusions;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.mixin.EntityInvoker;
import mchorse.bbs_mod.mixin.LivingEntityRollAccessor;
import mchorse.bbs_mod.mixin.client.ClientPlayerEntityAccessor;
import mchorse.bbs_mod.morphing.Morph;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.api.client.events.FilmEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import mchorse.bbs_mod.utils.clips.TimeWarpMap;
import java.util.HashMap;

public abstract class BaseFilmController
{
    public final Film film;

    public final Map<String, IEntity> entities = new LinkedHashMap<>();

    public boolean paused;
    public int exception = -1;

    private final AnchorResolver anchors = this::resolveAnchor;

    /**
     * Last whole scene tick each replay was updated at, so actions and
     * effects run once per scene tick under a speed clip.
     */
    private final Map<String, Integer> sceneTicks = new HashMap<>();

    /**
     * Scene time that passed since the previous update of the replay being
     * updated: one tick normally, a fraction of it or several under a speed
     * clip, none while frozen.
     */
    protected float sceneStep = 1F;

    private static final Matrix4f IDENTITY = new Matrix4f();
    private static final Vector3f TEMP_VECTOR = new Vector3f();

    public BaseFilmController(Film film)
    {
        this.film = film;
    }

    private List<Replay> replays()
    {
        return this.film == null ? Collections.emptyList() : this.film.replays.getList();
    }

    public Map<String, IEntity> getEntities()
    {
        return this.entities;
    }

    /**
     * Whether speed clips change the pace of the actors. Off while
     * recording, so a take is always made at the real pace.
     */
    protected boolean usesTimeWarp()
    {
        return true;
    }

    public TimeWarpMap getTimeWarp()
    {
        return this.film == null || !this.usesTimeWarp() ? TimeWarpMap.IDENTITY : this.film.camera.getTimeWarp();
    }

    /**
     * Time of the replay at the given film tick and transition: scene time
     * under the speed clips, looped by the replay.
     */
    public float replayTime(Replay replay, int tick, float delta)
    {
        TimeWarpMap warp = this.getTimeWarp();
        float film = tick + delta;
        float held = this.heldTime(film);

        if (!warp.isActive())
        {
            if (held == film)
            {
                return replay.getTick(tick) + delta;
            }

            int whole = (int) Math.floor(held);

            return replay.getTick(whole) + (held - whole);
        }

        return replay.getTime(warp.sourceTime(held));
    }

    protected float heldTime(float time)
    {
        if (this.film == null || !this.usesTimeWarp())
        {
            return time;
        }

        return StopMotionClip.quantize(this.film.camera, time, false);
    }

    private void applyBoil(Replay replay, int tick, IEntity entity)
    {
        if (this.film == null || !this.usesTimeWarp())
        {
            return;
        }

        StopMotionClip stop = StopMotionClip.find(this.film.camera, tick, false);

        if (stop == null || stop.boil.get() <= 0F)
        {
            return;
        }

        float[] offset = stop.boilOffset(tick, replay.getId());

        entity.setPosition(entity.getX() + offset[0], entity.getY() + offset[1], entity.getZ() + offset[2]);
        entity.setYaw(entity.getYaw() + offset[3]);
        entity.setHeadYaw(entity.getHeadYaw() + offset[3]);
        entity.setBodyYaw(entity.getBodyYaw() + offset[3]);
    }

    private boolean steppedAt(int tick)
    {
        return this.film != null && this.usesTimeWarp() && StopMotionClip.steps(this.film.camera, tick, false);
    }

    private static void snapPrevious(IEntity entity)
    {
        entity.setPrevX(entity.getX());
        entity.setPrevY(entity.getY());
        entity.setPrevZ(entity.getZ());
        entity.setPrevYaw(entity.getYaw());
        entity.setPrevHeadYaw(entity.getHeadYaw());
        entity.setPrevPitch(entity.getPitch());
        entity.setPrevBodyYaw(entity.getBodyYaw());
        entity.snapRest();
    }

    private static int whole(float time)
    {
        return (int) Math.floor(time);
    }

    /**
     * Client actions of the replay at the given time. Under a speed clip
     * they run once for every scene tick passed since the last update.
     */
    protected void applyActions(Replay replay, float time, IEntity entity)
    {
        int now = whole(time);

        if (!this.getTimeWarp().isActive())
        {
            replay.applyClientActions(now, entity, this.film);

            return;
        }

        Integer last = this.sceneTicks.get(replay.getId());

        if (last != null && now > last && now - last <= 8)
        {
            for (int tick = last + 1; tick <= now; tick++)
            {
                replay.applyClientActions(tick, entity, this.film);
            }
        }
        else if (last == null || now != last)
        {
            replay.applyClientActions(now, entity, this.film);
        }
    }

    public void togglePause()
    {
        this.paused = !this.paused;
    }

    public void createEntities()
    {
        this.entities.clear();
        this.sceneTicks.clear();

        if (this.film == null)
        {
            return;
        }

        int i = 0;

        for (Replay replay : this.film.replays.getList())
        {
            if (replay.enabled.get())
            {
                World world = MinecraftClient.getInstance().world;
                IEntity entity = new StubEntity(world);
                float ticks = this.replayTime(replay, this.getTick(), 0F);

                entity.setForm(FormUtils.copy(replay.form.get()));
                replay.keyframes.apply(ticks, entity);
                this.applyMtrSync(replay, ticks, entity, true);
                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());

                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevPitch(entity.getPitch());
                entity.setPrevBodyYaw(entity.getBodyYaw());
                entity.snapRest();

                this.entities.put(replay.getId(), entity);
            }

            i += 1;
        }

        FilmEvents.CREATED.invoker().onFilmCreated(this);
    }

    public abstract Map<String, Integer> getActors();

    public abstract int getTick();

    public boolean hasFinished()
    {
        return false;
    }

    public void update()
    {
        try (VeloceCompat.Scope ignored = VeloceCompat.enterReplayPlaybackScope())
        {
            int tick = this.getTick();

            VeloceCompat.observeTimelineStep(tick, 0.0F);
            this.updateEntities(tick);
        }
    }

    protected void updateEntities(int ticks)
    {
        FilmEvents.TICK_BEFORE.invoker().onFilmTick(this, ticks);

        if (this.film != null && this.film.worldTimeline != null)
        {
            if (MtrCompatHelper.isMtrLoaded())
            {
                MtrCompatHelper.registerWorldTimelineBridge();
            }

            this.film.worldTimeline.apply(ticks);
        }

        List<Replay> replays = this.replays();

        for (int i = 0; i < replays.size(); i++)
        {
            Replay replay = replays.get(i);
            IEntity entity = this.entities.get(replay.getId());

            VehicleRide.syncSettings(this.film, replay, entity);

            if (entity == null || !this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                float time = this.replayTime(replay, ticks, 0F);
                int replayTicks = whole(time);
                Integer lastScene = this.sceneTicks.get(replay.getId());

                if (this.getTimeWarp().isActive())
                {
                    float step = time - this.replayTime(replay, ticks - 1, 0F);

                    this.sceneStep = step >= 0F ? step : 1F;
                }
                else
                {
                    this.sceneStep = 1F;
                }
                boolean fresh = !this.getTimeWarp().isActive() || lastScene == null || lastScene != replayTicks;

                this.prepareMtrLimbDelta(replay, replayTicks, entity);
                this.updateEntityAndForm(entity, replayTicks);
                this.applyReplay(replay, time, entity);

                this.applyBoil(replay, ticks, entity);

                if (this.steppedAt(ticks))
                {
                    snapPrevious(entity);
                }

                if (fresh)
                {
                    ItemUseEffects.tick(replay, entity, replayTicks);
                }

                this.sceneTicks.put(replay.getId(), replayTicks);

                Map<String, Integer> actors = this.getActors();

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof ActorEntity actor)
                        {
                            boolean mtrSynced = this.isMtrSyncedAt(replay, replayTicks);

                            float yaw = mtrSynced ? entity.getYaw() : replay.keyframes.yaw.interpolate(time).floatValue();
                            float pitch = mtrSynced ? entity.getPitch() : replay.keyframes.pitch.interpolate(time).floatValue();

                            actor.setYaw(yaw);
                            actor.setHeadYaw(mtrSynced ? entity.getHeadYaw() : replay.keyframes.headYaw.interpolate(time).floatValue());
                            actor.setBodyYaw(mtrSynced ? entity.getBodyYaw() : replay.keyframes.bodyYaw.interpolate(time).floatValue());
                            actor.setPitch(pitch);

                            double x = mtrSynced ? entity.getX() : replay.keyframes.x.interpolate(time);
                            double y = mtrSynced ? entity.getY() : replay.keyframes.y.interpolate(time);
                            double z = mtrSynced ? entity.getZ() : replay.keyframes.z.interpolate(time);

                            //? if >=1.20.4 {
                            actor.updateTrackedPositionAndAngles(x, y, z, yaw, pitch, 0);
                            //?} else {
                            /*actor.updateTrackedPositionAndAngles(x, y, z, yaw, pitch, 0, false);
                            *///?}
                            actor.setPosition(x, y, z);

                            entity.setHurtTimer(actor.hurtTime);

                            if (fresh)
                            {
                                replay.applyClientActions(replayTicks, new MCEntity(anEntity), this.film);
                            }
                        }
                        else if (anEntity instanceof PlayerEntity player)
                        {
                            float before = this.getTimeWarp().isActive() ? this.replayTime(replay, ticks - 1, 0F) : time - 1;
                            double x = replay.keyframes.x.interpolate(time);
                            double y = replay.keyframes.y.interpolate(time);
                            double z = replay.keyframes.z.interpolate(time);
                            double prevX = replay.keyframes.x.interpolate(before);
                            double prevY = replay.keyframes.y.interpolate(before);
                            double prevZ = replay.keyframes.z.interpolate(before);

                            player.setVelocity(x - prevX, y - prevY, z - prevZ);
                        }
                    }
                }
            }
        }

        FilmEvents.TICK_AFTER.invoker().onFilmTick(this, ticks);
    }

    public void updateEndWorld()
    {
        int ticks = this.getTick();

        List<Replay> replays = this.replays();

        for (int i = 0; i < replays.size(); i++)
        {
            Replay replay = replays.get(i);
            IEntity entity = this.entities.get(replay.getId());

            if (entity == null || !this.canUpdate(i, replay, entity, UpdateMode.UPDATE))
            {
                continue;
            }

            if (replay != null)
            {
                float replayTicks = this.replayTime(replay, ticks, 0F);

                Map<String, Integer> actors = this.getActors();

                if (actors != null)
                {
                    Integer entityId = actors.get(replay.getId());

                    if (entityId != null)
                    {
                        Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                        if (anEntity instanceof PlayerEntity player)
                        {
                            boolean mtrSynced = this.applyMtrSync(replay, replayTicks, entity, false);
                            double x = mtrSynced ? entity.getX() : replay.keyframes.x.interpolate(replayTicks);
                            double y = mtrSynced ? entity.getY() : replay.keyframes.y.interpolate(replayTicks);
                            double z = mtrSynced ? entity.getZ() : replay.keyframes.z.interpolate(replayTicks);
                            boolean sneaking = EntityState.isOn(replay.keyframes.state(EntityState.SNEAKING).interpolate(replayTicks));
                            boolean grounded = EntityState.isOn(replay.keyframes.state(EntityState.GROUNDED).interpolate(replayTicks));
                            boolean swimming = EntityState.isOn(replay.keyframes.state(EntityState.SWIMMING).interpolate(replayTicks));
                            boolean gliding = EntityState.isOn(replay.keyframes.state(EntityState.GLIDING).interpolate(replayTicks));

                            Vec3d pos = player.getPos();

                            double dY = y - pos.y - (grounded ? ReplayKeyframes.GRAVITY_PROBE : 0D);

                            player.move(MovementType.SELF, new Vec3d(x - pos.x, dY, z - pos.z));
                            player.setPosition(x, y, z);

                            player.setSneaking(sneaking);
                            player.setOnGround(grounded);

                            player.setSprinting(EntityState.isOn(replay.keyframes.state(EntityState.SPRINTING).interpolate(replayTicks)));

                            player.setSwimming(swimming);
                            ((EntityInvoker) player).bbs$setFlag(EntityState.FALL_FLYING_FLAG, gliding);
                            player.setPose(EntityState.pose(gliding, swimming, sneaking));
                            ((LivingEntityRollAccessor) player).bbs$setRoll(replay.keyframes.roll.interpolate(replayTicks).intValue());

                            float dx = (float) (player.getX() - player.prevX);
                            float dz = (float) (player.getZ() - player.prevZ);
                            float stride = grounded ? Math.min(0.1F, (float) Math.sqrt(dx * dx + dz * dz)) : 0F;

                            player.strideDistance = player.prevStrideDistance + (stride - player.prevStrideDistance) * 0.4F;

                            if (player instanceof ClientPlayerEntityAccessor accessor)
                            {
                                accessor.bbs$setIsSneakingPose(sneaking);
                            }

                            if (player instanceof ClientPlayerEntity playerEntity)
                            {
                                playerEntity.input.sneaking = sneaking;
                            }

                            player.fallDistance = replay.keyframes.fall.interpolate(replayTicks).floatValue();
                        }
                    }
                }
            }
        }
    }

    protected void updateEntityAndForm(IEntity entity, int tick)
    {
        entity.update();

        if (entity.getForm() != null)
        {
            entity.getForm().update(entity);
        }
    }

    protected void applyReplay(Replay replay, float time, IEntity entity)
    {
        int ticks = whole(time);

        replay.keyframes.apply(time, this.sceneStep, entity, null);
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

        LocomotionSmoother.apply(replay, time, this.getTimeWarp().isActive() ? 17F : 1F, entity);
        ReplayCrowdGlanceDriver.apply(replay, this.film, ticks, entity);
        this.applyActions(replay, time, entity);
    }

    protected boolean isMtrSyncedAt(Replay replay, float tick)
    {
        if (replay == null || !MtrConfig.isPlaybackSync() || !MtrCompatHelper.isMtrLoaded())
        {
            return false;
        }

        RecordFrame frame = replay.keyframes.getInterpolatedMtrFrame(tick);

        if (frame == null || !frame.isMtrRiding)
        {
            return false;
        }

        return MtrCompatHelper.getVehicleCarPose(MtrGovernor.resolveLiveId(frame.mtrVehicleId), frame.mtrCarNumber) != null;
    }

    protected void prepareMtrLimbDelta(Replay replay, int replayTicks, IEntity entity)
    {
        if (replay == null || entity == null || !MtrConfig.isPlaybackSync() || !MtrCompatHelper.isMtrLoaded())
        {
            return;
        }

        RecordFrame curr = replay.keyframes.getMtrFrame(replayTicks);

        if (curr == null || !curr.isMtrRiding)
        {
            return;
        }

        if (MtrCompatHelper.getVehicleCarPose(MtrGovernor.resolveLiveId(curr.mtrVehicleId), curr.mtrCarNumber) == null)
        {
            return;
        }

        RecordFrame prev = replay.keyframes.getMtrFrame(replayTicks - 1);

        if (prev != null && prev.isMtrRiding && prev.mtrVehicleId == curr.mtrVehicleId && prev.mtrCarNumber == curr.mtrCarNumber)
        {
            entity.setPrevX(entity.getX() - (curr.mtrLocalX - prev.mtrLocalX));
            entity.setPrevY(entity.getY() - (curr.mtrLocalY - prev.mtrLocalY));
            entity.setPrevZ(entity.getZ() - (curr.mtrLocalZ - prev.mtrLocalZ));
        }
        else
        {
            entity.setPrevX(entity.getX());
            entity.setPrevY(entity.getY());
            entity.setPrevZ(entity.getZ());
        }
    }

    protected boolean applyMtrSync(Replay replay, float tick, IEntity entity, boolean syncPrev)
    {
        if (replay == null || entity == null || !MtrConfig.isPlaybackSync() || !MtrCompatHelper.isMtrLoaded())
        {
            return false;
        }

        RecordFrame frame = replay.keyframes.getInterpolatedMtrFrame(tick);

        if (frame == null || !frame.isMtrRiding)
        {
            return false;
        }

        MtrCompatHelper.PositionAndRotation carPose = MtrCompatHelper.getVehicleCarPose(MtrGovernor.resolveLiveId(frame.mtrVehicleId), frame.mtrCarNumber);

        if (carPose == null)
        {
            return false;
        }

        MtrCompatHelper.TransformedPose worldPose = MtrCompatHelper.transformToWorld(
            carPose,
            frame.mtrLocalX,
            frame.mtrLocalY,
            frame.mtrLocalZ,
            frame.mtrLocalYaw,
            frame.mtrLocalPitch
        );

        if (worldPose == null)
        {
            return false;
        }

        float recordedYaw = replay.keyframes.yaw.interpolate(tick).floatValue();
        float recordedHeadYaw = replay.keyframes.headYaw.interpolate(tick).floatValue();
        float recordedBodyYaw = replay.keyframes.bodyYaw.interpolate(tick).floatValue();

        float headOffset = MathHelper.wrapDegrees(recordedHeadYaw - recordedYaw);
        float bodyOffset = MathHelper.wrapDegrees(recordedBodyYaw - recordedYaw);

        float worldHeadYaw = worldPose.yaw + headOffset;
        float worldBodyYaw = worldPose.yaw + bodyOffset;

        entity.setPosition(worldPose.x, worldPose.y, worldPose.z);
        entity.setYaw(worldPose.yaw);
        entity.setPitch(worldPose.pitch);
        entity.setHeadYaw(worldHeadYaw);
        entity.setBodyYaw(worldBodyYaw);

        if (syncPrev)
        {
            entity.setPrevX(worldPose.x);
            entity.setPrevY(worldPose.y);
            entity.setPrevZ(worldPose.z);
            entity.setPrevYaw(worldPose.yaw);
            entity.setPrevPitch(worldPose.pitch);
            entity.setPrevHeadYaw(worldHeadYaw);
            entity.setPrevBodyYaw(worldBodyYaw);
        }

        return true;
    }

    public void startRenderFrame(float transition)
    {
        if (this.film != null && this.film.worldTimeline != null)
        {
            if (MtrCompatHelper.isMtrLoaded())
            {
                MtrCompatHelper.registerWorldTimelineBridge();
            }

            this.film.worldTimeline.apply(this.getTick() + (this.paused ? 0F : transition));
        }

        List<Replay> replays = this.replays();

        for (int i = 0; i < replays.size(); i++)
        {
            Replay replay = replays.get(i);
            IEntity entity = this.entities.get(replay.getId());

            if (entity == null || !this.canUpdate(i, replay, entity, UpdateMode.PROPERTIES))
            {
                continue;
            }

            float delta = this.getTransition(entity, transition);
            float exactTick = this.replayTime(replay, this.getTick(), delta);
            boolean mtrSynced = this.applyMtrSync(replay, exactTick, entity, true);

            Form form1 = entity.getForm();

            this.applyTracks(replay, form1, exactTick, delta);

            Hands hands = Hands.of(replay, exactTick);

            List<EmoteLayer> gestures = EmoteLayer.sample(replay.keyframes.gesture, exactTick, Emote.Kind.GESTURE.blend);
            List<EmoteLayer> styles = EmoteLayer.sample(replay.keyframes.restStyle, exactTick, Emote.Kind.SITTING.blend);

            Climb.State climb = Climb.sample(replay.keyframes.climb, replay.keyframes.climbProgress, replay.keyframes.climbTired, exactTick);

            this.applyHold(entity, hands);
            this.applyEmotes(entity, gestures, styles);
            this.applyClimb(entity, climb, exactTick);

            ItemUsePose.Use use = ReplayItemUse.compute(replay, exactTick, true);
            ItemUsePose.Use offUse = ReplayItemUse.compute(replay, exactTick, false);

            ThirdPersonItemUse.set(ThirdPersonItemUse.keyOf(entity), use, offUse);

            Map<String, Integer> actors = this.getActors();

            if (actors != null)
            {
                Integer entityId = actors.get(replay.getId());

                if (entityId != null)
                {
                    Entity anEntity = MinecraftClient.getInstance().world.getEntityById(entityId);

                    ThirdPersonItemUse.set(anEntity, use, offUse);

                    if (anEntity instanceof ActorEntity actor)
                    {
                        this.applyTracks(replay, actor.getForm(), exactTick, delta);
                        this.applyHold(actor.getEntity(), hands);
                        this.applyEmotes(actor.getEntity(), gestures, styles);
                        this.applyClimb(actor.getEntity(), climb, exactTick);

                        if (mtrSynced)
                        {
                            actor.setPosition(entity.getX(), entity.getY(), entity.getZ());
                            actor.prevX = entity.getX();
                            actor.prevY = entity.getY();
                            actor.prevZ = entity.getZ();
                            actor.lastRenderX = entity.getX();
                            actor.lastRenderY = entity.getY();
                            actor.lastRenderZ = entity.getZ();
                            actor.setYaw(entity.getYaw());
                            actor.setHeadYaw(entity.getHeadYaw());
                            actor.setBodyYaw(entity.getBodyYaw());
                            actor.setPitch(entity.getPitch());
                            actor.prevYaw = entity.getYaw();
                            actor.prevHeadYaw = entity.getHeadYaw();
                            actor.prevBodyYaw = entity.getBodyYaw();
                            actor.prevPitch = entity.getPitch();
                        }
                    }
                    else if (anEntity instanceof PlayerEntity player)
                    {
                        LivePlayerItemUse.apply(player, use, offUse);

                        Morph morph = Morph.getMorph(player);

                        if (morph != null)
                        {
                            this.applyTracks(replay, morph.getForm(), exactTick, delta);
                            this.applyHold(morph.entity, hands);
                            this.applyEmotes(morph.entity, gestures, styles);
                            this.applyClimb(morph.entity, climb, exactTick);
                        }

                        float yawHead = mtrSynced ? entity.getHeadYaw() : replay.keyframes.headYaw.interpolate(exactTick).floatValue();
                        float yawBody = mtrSynced ? entity.getBodyYaw() : replay.keyframes.bodyYaw.interpolate(exactTick).floatValue();
                        float pitch = mtrSynced ? entity.getPitch() : replay.keyframes.pitch.interpolate(exactTick).floatValue();

                        player.setYaw(yawHead);
                        player.setHeadYaw(yawHead);
                        player.setPitch(pitch);
                        player.setBodyYaw(yawBody);
                        player.prevYaw = yawHead;
                        player.prevHeadYaw = yawHead;
                        player.prevPitch = pitch;
                        player.prevBodyYaw = yawBody;
                    }
                }
            }
        }
    }

    private void applyEmotes(IEntity entity, List<EmoteLayer> gestures, List<EmoteLayer> styles)
    {
        EmoteState emotes = entity.getEmotes();

        if (emotes != null && !emotes.live)
        {
            emotes.set(gestures, styles);
        }
    }

    private void applyClimb(IEntity entity, Climb.State state, float tick)
    {
        Climb climb = entity.getClimb();

        if (climb != null && !climb.live)
        {
            climb.set(state, tick);
        }
    }

    private void applyHold(IEntity entity, Hands hands)
    {
        HandHold hold = entity.getHold();

        if (hold == null || hold.live)
        {
            return;
        }

        hold.right.set(this.held(hands.right), hands.right, hands.right.weight());
        hold.left.set(this.held(hands.left), hands.left, hands.left.weight());
        hold.setMotion(hands.time, hands.stirX, hands.stirY);
        hold.setStrain(hands.strain);
    }

    private IEntity held(HandHold.Grip grip)
    {
        return grip.weight() <= 0F || grip.isBlock() ? null : this.entities.get(grip.id());
    }

    private record Hands(HandHold.Grip right, HandHold.Grip left, float time, float stirX, float stirY, float strain)
    {
        private static final float STRAIN_WINDOW = 4F;

        private static Hands of(Replay replay, float tick)
        {
            HandHold.Grip right = HandHold.sample(replay.keyframes.holding, tick, true);
            HandHold.Grip left = HandHold.sample(replay.keyframes.holding, tick, false);
            boolean stirs = (right.isInside() || left.isInside()) && replay.pov.cursorVisible.interpolate(tick, false);

            return new Hands(right, left, tick,
                stirs ? OpenableAnimator.stirX(replay.pov.cursorX.interpolate(tick, 0D)) : 0F,
                stirs ? OpenableAnimator.stirY(replay.pov.cursorY.interpolate(tick, 0D)) : 0F,
                right.isPush() || left.isPush() ? strain(replay, tick) : 0F);
        }

        private static float strain(Replay replay, float tick)
        {
            double yaw = Math.toRadians(replay.keyframes.bodyYaw.interpolate(tick, 0D));
            double x = replay.keyframes.x.interpolate(tick + STRAIN_WINDOW, 0D) - replay.keyframes.x.interpolate(tick - STRAIN_WINDOW, 0D);
            double z = replay.keyframes.z.interpolate(tick + STRAIN_WINDOW, 0D) - replay.keyframes.z.interpolate(tick - STRAIN_WINDOW, 0D);

            return HandHold.strain((float) ((z * Math.cos(yaw) - x * Math.sin(yaw)) / (STRAIN_WINDOW * 2F * HandHold.PUSH_SPEED)));
        }
    }

    protected void applyTracks(Replay replay, Form root, float tick, float transition)
    {
        if (replay == null || root == null)
        {
            return;
        }

        TrackBehaviours.clearOverrides(root);

        replay.properties.apply(TrackContext.frame(root, transition, this.anchors), tick, 1F);
    }

    private Vector3f resolveAnchor(Anchor anchor, float transition)
    {
        return resolveAnchor(this.entities, anchor, transition);
    }

    public static Vector3f resolveAnchor(Map<String, IEntity> entities, Anchor anchor, float transition)
    {
        if (entities.get(anchor.replay) == null)
        {
            return null;
        }

        Pair<Matrix4f, Float> matrix = FilmMatrices.getTotalMatrix(entities, anchor, IDENTITY, 0D, 0D, 0D, transition, 0, true);

        return (matrix.a != null ? matrix.a : IDENTITY).getTranslation(TEMP_VECTOR);
    }

    protected float getTransition(IEntity entity, float transition)
    {
        if (VehicleRide.isRidden(entity))
        {
            return transition;
        }

        return this.paused ? 0F : transition;
    }

    protected boolean canUpdate(int i, Replay replay, IEntity entity, UpdateMode updateMode)
    {
        if (VehicleRide.isRidden(this.film, replay))
        {
            return true;
        }

        if (this.paused && (updateMode == UpdateMode.UPDATE))
        {
            return false;
        }

        return i != this.exception;
    }

    private static final double CULL_RADIUS = 32D;

    public void render(WorldRenderContext context)
    {
        try (VeloceCompat.Scope ignored = VeloceCompat.enterReplayPlaybackScope())
        {
            VeloceCompat.observeTimelineStep(this.getTick(), context./*$ wtd*/tickDelta()/**/);
            this.renderInternal(context);
        }
    }

    private void renderInternal(WorldRenderContext context)
    {
        RenderSystem.enableDepthTest();

        BBSProfiler.begin(BBSProfiler.Timer.WORLD_FORMS);

        List<Replay> replays = this.replays();
        Frustum frustum = BBSSettings.frustumCulling.get() && !BBSRendering.isIrisShadowPass() && !FormPortals.isPassActive() ? context.frustum() : null;

        for (int i = 0; i < replays.size(); i++)
        {
            Replay replay = replays.get(i);
            IEntity entity = this.entities.get(replay.getId());

            if (entity == null || !this.canUpdate(i, replay, entity, UpdateMode.RENDER))
            {
                continue;
            }

            if (!this.claimActor(replay, entity))
            {
                continue;
            }

            float renderTick = this.replayTime(replay, this.getTick(), this.getTransition(entity, context./*$ wtd*/tickDelta()/**/));

            this.applyMtrSync(replay, renderTick, entity, true);
            RainShelters.add(this.entities, replay, entity, this.getTransition(entity, context./*$ wtd*/tickDelta()/**/));

            if (frustum != null && this.isCulled(frustum, replay, entity))
            {
                continue;
            }

            this.renderEntity(context, replay, entity);
        }

        BBSProfiler.end(BBSProfiler.Timer.WORLD_FORMS);

        FilmEvents.RENDER_AFTER.invoker().onFilmRender(this, context);
    }

    private boolean isCulled(Frustum frustum, Replay replay, IEntity entity)
    {
        Form form = entity.getForm();

        if (FormPortals.hasPortal(form))
        {
            return false;
        }

        if (form == null || form.anchor.get().hasTarget())
        {
            return false;
        }

        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();

        return !frustum.isVisible(new Box(
            x - CULL_RADIUS, y - CULL_RADIUS, z - CULL_RADIUS,
            x + CULL_RADIUS, y + CULL_RADIUS, z + CULL_RADIUS
        ));
    }

    private boolean claimActor(Replay replay, IEntity entity)
    {
        if (!replay.actor.get())
        {
            return true;
        }

        Map<String, Integer> actors = this.getActors();
        Integer entityId = actors == null ? null : actors.get(replay.getId());

        if (entityId != null)
        {
            BBSModClient.getFilms().markActorDrawn(entityId);

            if (MinecraftClient.getInstance().world.getEntityById(entityId) instanceof ActorEntity actor)
            {
                int recorded = replay.keyframes.damage.interpolate(whole(this.replayTime(replay, this.getTick(), 0F))).intValue();

                entity.setHurtTimer(Math.max(recorded, actor.hurtTime));

                entity.setDeathTime(actor.deathTime);

                return true;
            }
        }

        return entity.getDeathTime() <= 0;
    }

    protected void renderEntity(WorldRenderContext context, Replay replay, IEntity entity)
    {
        FilmControllerContext filmContext = getFilmControllerContext(context, replay, entity);

        filmContext.transition = getTransition(entity, context./*$ wtd*/tickDelta()/**/);

        FilmEntityRenderer.renderEntity(filmContext);

        this.renderIllusionTrail(context, replay, entity);
    }

    private void renderIllusionTrail(WorldRenderContext context, Replay replay, IEntity entity)
    {
        Form form = entity.getForm();

        if (form == null || !form.illusions.isActive() || form.illusions.delay.get() <= 0 || FormIllusions.isDrawing())
        {
            return;
        }

        FormIllusionValues illusions = form.illusions;
        float now = this.replayTime(replay, this.getTick(), this.getTransition(entity, context./*$ wtd*/tickDelta()/**/));

        double x = entity.getX();
        double y = entity.getY();
        double z = entity.getZ();
        double px = entity.getPrevX();
        double py = entity.getPrevY();
        double pz = entity.getPrevZ();
        float yaw = entity.getYaw();
        float headYaw = entity.getHeadYaw();
        float bodyYaw = entity.getBodyYaw();
        float pitch = entity.getPitch();
        float pyaw = entity.getPrevYaw();
        float pHeadYaw = entity.getPrevHeadYaw();
        float pBodyYaw = entity.getPrevBodyYaw();
        float pPitch = entity.getPrevPitch();
        boolean drew = false;

        FormIllusions.begin();

        try
        {
            for (int n = 1; n <= illusions.count.get(); n++)
            {
                float opacity = illusions.opacityOf(n);
                float tick = now - illusions.delay.get() * n;

                if (tick < 0F)
                {
                    break;
                }

                if (opacity <= 0.003F)
                {
                    continue;
                }

                replay.keyframes.apply(tick, entity);
                this.applyMtrSync(replay, tick, entity, true);
                replay.properties.applyProperties(form, tick);
                entity.setPrevX(entity.getX());
                entity.setPrevY(entity.getY());
                entity.setPrevZ(entity.getZ());
                entity.setPrevYaw(entity.getYaw());
                entity.setPrevHeadYaw(entity.getHeadYaw());
                entity.setPrevBodyYaw(entity.getBodyYaw());
                entity.snapRest();
                entity.setPrevPitch(entity.getPitch());
                RenderFrame.invalidate();

                FilmControllerContext ghost = this.getFilmControllerContext(context, replay, entity)
                    .color(Colors.setA(Colors.WHITE, opacity))
                    .transition(0F);

                FilmEntityRenderer.renderEntity(ghost);
                drew = true;
            }
        }
        finally
        {
            FormIllusions.end();

            if (drew)
            {
                replay.keyframes.apply(now, entity);
                this.applyMtrSync(replay, now, entity, true);
                replay.properties.applyProperties(form, now);
                RenderFrame.invalidate();

                entity.setPosition(x, y, z);
                entity.setPrevX(px);
                entity.setPrevY(py);
                entity.setPrevZ(pz);
                entity.setYaw(yaw);
                entity.setHeadYaw(headYaw);
                entity.setBodyYaw(bodyYaw);
                entity.setPitch(pitch);
                entity.setPrevYaw(pyaw);
                entity.setPrevHeadYaw(pHeadYaw);
                entity.setPrevBodyYaw(pBodyYaw);
                entity.setPrevPitch(pPitch);
            }
        }
    }

    protected FilmControllerContext getFilmControllerContext(WorldRenderContext context, Replay replay, IEntity entity)
    {
        return FilmControllerContext.instance
            .setup(this.entities, entity, replay, context)
            .shadow(replay.shadow.get(), replay.shadowSize.get())
            .nameTag(replay.nameTag.get())
            .relative(replay.relative.get());
    }

    public void shutdown()
    {
        FilmEvents.SHUTDOWN.invoker().onFilmShutdown(this);

        if (this.film != null && this.film.worldTimeline != null)
        {
            this.film.worldTimeline.resetAll();
        }

        this.entities.clear();

        ThirdPersonItemUse.clear();
        ItemUseEffects.clear();
        LivePlayerItemUse.clear();
    }

    public static enum UpdateMode
    {
        UPDATE, RENDER, PROPERTIES;
    }
}
