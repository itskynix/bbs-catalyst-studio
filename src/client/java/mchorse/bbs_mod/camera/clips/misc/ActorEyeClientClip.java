package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.modifiers.ActorEyeClip;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.film.eye.ActorEyeState;
import mchorse.bbs_mod.film.eye.PovActions;
import mchorse.bbs_mod.film.eye.PovHands;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayPov;
import mchorse.bbs_mod.forms.entities.EntityState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.fluid.FluidState;
import net.minecraft.util.UseAction;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;

public class ActorEyeClientClip extends ActorEyeClip
{
    private static final double THIRD_PERSON_DISTANCE = 4D;
    private static final float HARDCORE_TURN = 50F;

    private static final double STAND_EYE = 1.62D;
    private static final double SNEAK_DROP = 0.35D;
    private static final double MAX_EYE_STEP = 2D;
    private static final double HEAD_PIVOT = 0.25D;
    private static final double LOW_EYE = 0.4D;

    private static final double SPRINT_FOV = 1.15D;
    private static final double FLYING_FOV = 1.1D;
    private static final int FOV_TICKS = 8;
    private static final float SPYGLASS_FOV = 0.1F;
    private static final float FLUID_FOV = 0.85714287F;

    private final Position damped = new Position();
    private float dampedTime = Float.NaN;

    private double eyeHeight;
    private float eyeTime = Float.NaN;
    private long eyeNanos;

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        List<IEntity> entities = this.getEntities(context);

        if (entities.isEmpty())
        {
            return;
        }

        IEntity entity = entities.get(0);
        Replay replay = PovHands.findReplay(this.selector.get());
        ReplayPov pov = replay == null ? null : replay.pov;
        float filmTick = context.ticks + context.transition;
        float replayTick = replay == null ? filmTick : mchorse.bbs_mod.film.SceneTime.of(replay, context.ticks, context.transition);
        boolean recorded = entity instanceof mchorse.bbs_mod.recap.RecapActor;

        if (recorded && replay != null)
        {
            replayTick = mchorse.bbs_mod.recap.RecapScene.povTick();
        }
        float tick = context.relativeTick + context.transition;
        Point offset = this.offsetAt(tick);

        if (pov != null)
        {
            offset = new Point(offset.x + keyed(pov.eyeOffsetX, replayTick), offset.y + keyed(pov.eyeOffsetY, replayTick), offset.z + keyed(pov.eyeOffsetZ, replayTick));
        }

        Point angle = this.angleAt(tick);
        boolean headLook = this.headLook.get();
        boolean attached = this.headAttach.get() || isAnchored(entity);
        TrackerFrame frame = attached && headLook && !(recorded && "head".equals(this.bone.get())) ? TrackerFrame.resolve(((CameraClipContext) context).entities, entity, this.bone.get(),
            position.point.x, position.point.y, position.point.z, context.transition) : null;
        float body = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), context.transition) + 180F;

        double x;
        double y;
        double z;
        float yaw;
        float pitch;
        float roll;

        if (frame != null)
        {
            Vector3d point = frame.position(offset);
            Angle turned = frame.angles(angle);

            x = point.x;
            y = point.y;
            z = point.z;
            yaw = turned.yaw;
            pitch = turned.pitch;
            roll = turned.roll;

            if (entity.isFallFlying())
            {
                yaw = Lerps.lerp(entity.getPrevHeadYaw(), entity.getHeadYaw(), context.transition) + 180F + (float) angle.y;
                pitch = Lerps.lerp(entity.getPrevPitch(), entity.getPitch(), context.transition) + (float) angle.x;
                roll = (float) angle.z;
            }
        }
        else
        {
            x = Lerps.lerp(entity.getPrevX(), entity.getX(), context.transition) + offset.x;
            y = Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition) + entity.getEyeHeight() + offset.y;

            z = Lerps.lerp(entity.getPrevZ(), entity.getZ(), context.transition) + offset.z;

            Vector3f rest = entity.getRestEyes(context.transition);

            if (rest != null)
            {
                x += rest.x;
                y += rest.y - entity.getEyeHeight();
                z += rest.z;
            }

            if (recorded || !attached)
            {
                y -= HEAD_PIVOT;
            }

            if (!recorded && !(entity instanceof MCEntity && !attached))
            {
                if (!attached && (entity.isFallFlying() || entity.isSwimming()))
                {
                    y += LOW_EYE - entity.getEyeHeight();
                }
                else if (entity.isSneaking())
                {
                    y -= SNEAK_DROP * entity.getEyeHeight() / STAND_EYE;
                }
            }

            if (!attached)
            {
                double turn = Math.toRadians(headLook ? Lerps.lerp(entity.getPrevHeadYaw(), entity.getHeadYaw(), context.transition) : body - 180F);

                x += offset.x * Math.cos(turn) - offset.z * Math.sin(turn) - offset.x;
                z += offset.x * Math.sin(turn) + offset.z * Math.cos(turn) - offset.z;
            }

            yaw = (headLook ? Lerps.lerp(entity.getPrevHeadYaw(), entity.getHeadYaw(), context.transition) + 180F : body) + (float) angle.y;
            pitch = (headLook ? Lerps.lerp(entity.getPrevPitch(), entity.getPitch(), context.transition) : 0F) + (float) angle.x;
            roll = (float) angle.z;

            if (headLook && this.perspective.get() == PERSPECTIVE_FIRST)
            {
                roll += entity.getRestRoll(context.transition);
            }
        }

        if (this.hardcoreLook.get() || (pov != null && pov.hardcoreLook.get()))
        {
            yaw = body + MathUtils.clamp(wrap(yaw - body), -HARDCORE_TURN, HARDCORE_TURN);
        }

        float fov = this.fov.get();

        if (pov != null)
        {
            yaw += (float) keyed(pov.eyeYaw, replayTick);
            pitch += (float) keyed(pov.eyePitch, replayTick);
            roll += (float) keyed(pov.eyeRoll, replayTick);

            if (!pov.fov.isEmpty())
            {
                fov = pov.fov.interpolate(replayTick, (double) fov).floatValue();
            }

            if (this.outCameraShake.get() && pov.cameraShake.get())
            {
                float hurt = replay.keyframes.damage.isEmpty()
                    ? entity.getHurtTimer() - context.transition
                    : replay.keyframes.damage.interpolate(replayTick, 0D).floatValue();

                roll += PovActions.hurtRoll(hurt, PovActions.HURT_TICKS);
            }

            float[] tilt = PovActions.viewTilt(replay, replayTick, this.outPovActions.get() && this.outCameraShake.get(), this.outScreenEffects.get());

            pitch += tilt[0];
            roll += tilt[1];
            fov = (fov + tilt[2]) * tilt[3];
        }

        double lift = 0D;

        if (this.outCameraShake.get() && (pov == null || pov.cameraShake.get()))
        {
            float[] bob = PovHands.bob(replay, entity, replayTick, context.transition);
            float p = bob[0] * (float) Math.PI;
            float h = bob[1];

            pitch += Math.abs((float) Math.cos(p - 0.2F) * h) * 5.0F;
            roll += (float) Math.sin(p) * h * 3.0F;

            if (!attached)
            {
                double side = Math.sin(p) * h * 0.5D;
                double turn = Math.toRadians(yaw - 180F);

                x += Math.cos(turn) * side;
                z += Math.sin(turn) * side;
                lift = Math.abs(Math.cos(p) * h);
            }
        }

        if (this.perspective.get() == PERSPECTIVE_FIRST)
        {
            fov *= fovMultiplier(replay, entity, replayTick, attached);

            if (!attached && isInFluid(entity.getWorld(), x, y, z))
            {
                fov *= FLUID_FOV;
            }
        }

        if (!Double.isFinite(x + y + z) || !Float.isFinite(yaw + pitch + roll))
        {
            if (Float.isNaN(this.dampedTime))
            {
                return;
            }

            x = this.damped.point.x;
            y = this.damped.point.y;
            z = this.damped.point.z;
            yaw = this.damped.angle.yaw;
            pitch = this.damped.angle.pitch;
            roll = this.damped.angle.roll;
        }

        double feet = Lerps.lerp(entity.getPrevY(), entity.getY(), context.transition);

        y = feet + this.smoothEye(filmTick, y - feet) + lift;

        this.damp(filmTick, x, y, z, yaw, pitch, roll, isAnchored(entity));

        double px = this.damped.point.x;
        double py = this.damped.point.y;
        double pz = this.damped.point.z;
        float pyaw = this.damped.angle.yaw;
        float ppitch = this.damped.angle.pitch;
        int perspective = this.perspective.get();

        if (perspective != PERSPECTIVE_FIRST)
        {
            Vec3d eye = new Vec3d(px, py, pz);
            Vec3d forward = Vec3d.fromPolar(ppitch, pyaw - 180F);
            Vec3d away = perspective == PERSPECTIVE_BACK ? forward.negate() : forward;
            double distance = THIRD_PERSON_DISTANCE;
            World world = entity.getWorld();

            if (world != null)
            {
                BlockHitResult hit = RayTracing.rayTrace(world, eye, away, distance);

                if (hit != null && hit.getType() != HitResult.Type.MISS)
                {
                    distance = Math.max(0D, hit.getPos().distanceTo(eye) - 0.1D);
                }
            }

            px = eye.x + away.x * distance;
            py = eye.y + away.y * distance;
            pz = eye.z + away.z * distance;

            if (perspective == PERSPECTIVE_FRONT)
            {
                pyaw += 180F;
                ppitch = -ppitch;
            }
        }

        position.point.set(px, py, pz);
        position.angle.yaw = pyaw;
        position.angle.pitch = ppitch;
        position.angle.roll = this.damped.angle.roll;
        position.angle.fov = fov;

        ActorEyeState.report(entity, this, replay, px, py, pz, replayTick, perspective == PERSPECTIVE_FIRST);
    }

    private static boolean isAnchored(IEntity entity)
    {
        Form form = entity.getForm();
        Anchor anchor = form == null ? null : form.anchor.get();

        return anchor != null && (anchor.hasTarget() || (anchor.previous != null && anchor.previous.hasTarget()));
    }

    private static double keyed(KeyframeChannel<Double> channel, float tick)
    {
        return channel.isEmpty() ? 0D : channel.interpolate(tick, 0D);
    }

    private static boolean isInFluid(World world, double x, double y, double z)
    {
        if (world == null || !Double.isFinite(x + y + z))
        {
            return false;
        }

        BlockPos pos = BlockPos.ofFloored(x, y, z);
        FluidState fluid = world.getFluidState(pos);

        return !fluid.isEmpty() && y < pos.getY() + fluid.getHeight(world, pos);
    }

    private static float fovMultiplier(Replay replay, IEntity entity, float tick, boolean attached)
    {
        if (replay != null && !replay.pov.fovMultiplier.isEmpty())
        {
            return replay.pov.fovMultiplier.interpolate(tick, 1D).floatValue();
        }

        float multiplier = 1F - pullProgress(replay, entity, tick) * 0.15F;
        float spyglass = PovHands.spyglassTicks(replay, entity, tick);

        if (replay != null && !attached)
        {
            multiplier *= movementFov(replay, tick);
        }

        if (spyglass >= 0F)
        {
            multiplier = SPYGLASS_FOV + (multiplier - SPYGLASS_FOV) * (float) Math.pow(0.5D, spyglass);
        }

        return multiplier;
    }

    private static float movementFov(Replay replay, float tick)
    {
        KeyframeChannel<Double> sprinting = replay.keyframes.state(EntityState.SPRINTING);
        KeyframeChannel<Double> flying = replay.keyframes.state(EntityState.FLYING);

        if (sprinting.isEmpty() && flying.isEmpty())
        {
            return 1F;
        }

        int now = (int) Math.floor(tick);
        double value = movementFov(sprinting, flying, now - FOV_TICKS);
        double last = value;

        for (int t = now - FOV_TICKS + 1; t <= now + 1; t++)
        {
            last = value;
            value += (movementFov(sprinting, flying, t) - value) * 0.5D;
        }

        return (float) (last + (value - last) * (tick - now));
    }

    private static double movementFov(KeyframeChannel<Double> sprinting, KeyframeChannel<Double> flying, float tick)
    {
        double fov = 1D;

        if (!sprinting.isEmpty() && EntityState.isOn(sprinting.interpolate(tick, 0D)))
        {
            fov *= SPRINT_FOV;
        }

        if (!flying.isEmpty() && EntityState.isOn(flying.interpolate(tick, 0D)))
        {
            fov *= FLYING_FOV;
        }

        return fov;
    }

    private static float pullProgress(Replay replay, IEntity entity, float tick)
    {
        for (int i = 0; i < 2; i++)
        {
            ItemUsePose.Use use = PovHands.useOf(replay, entity, i == 0, tick);

            if (use != null && use.action() == UseAction.BOW)
            {
                float progress = Math.max(0.0F, use.elapsed() / 20.0F);

                return progress > 1.0F ? 1.0F : progress * progress;
            }
        }

        return 0.0F;
    }

    private double smoothEye(float time, double target)
    {
        long now = System.nanoTime();
        float dt = time - this.eyeTime;

        if (Float.isNaN(this.eyeTime) || dt < 0F || dt > 4F || Math.abs(target - this.eyeHeight) > MAX_EYE_STEP)
        {
            this.eyeHeight = target;
        }
        else
        {
            if (dt == 0F)
            {
                dt = Math.min(4F, (now - this.eyeNanos) / 50_000_000F);
            }

            this.eyeHeight += (target - this.eyeHeight) * (1D - Math.pow(0.5D, dt));
        }

        this.eyeTime = time;
        this.eyeNanos = now;

        return this.eyeHeight;
    }

    private void damp(float time, double x, double y, double z, float yaw, float pitch, float roll, boolean carried)
    {
        float damping = Math.min(this.damping.get(), 0.98F);
        float dt = time - this.dampedTime;

        if (damping <= 0F || Float.isNaN(this.dampedTime) || dt < 0F || dt > 4F)
        {
            this.damped.point.set(x, y, z);
            this.damped.angle.yaw = yaw;
            this.damped.angle.pitch = pitch;
            this.damped.angle.roll = roll;
            this.dampedTime = time;

            return;
        }

        if (dt == 0F)
        {
            return;
        }

        float follow = 1F - (float) Math.pow(damping, dt);
        Position d = this.damped;

        if (carried)
        {
            d.point.set(x, y, z);
        }
        else
        {
            d.point.set(d.point.x + (x - d.point.x) * follow, d.point.y + (y - d.point.y) * follow, d.point.z + (z - d.point.z) * follow);
        }

        d.angle.yaw += wrap(yaw - d.angle.yaw) * follow;
        d.angle.pitch += (pitch - d.angle.pitch) * follow;
        d.angle.roll += wrap(roll - d.angle.roll) * follow;
        this.dampedTime = time;
    }

    private static float wrap(float degrees)
    {
        degrees %= 360F;

        if (degrees > 180F)
        {
            degrees -= 360F;
        }
        else if (degrees < -180F)
        {
            degrees += 360F;
        }

        return degrees;
    }

    @Override
    protected Clip create()
    {
        return new ActorEyeClientClip();
    }
}
