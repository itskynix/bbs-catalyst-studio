package mchorse.bbs_mod.camera.clips.overwrite;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.CameraMount;
import mchorse.bbs_mod.camera.clips.IFocusPoint;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.RayTracing;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Map;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.camera.data.Angle;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ProCameraClip extends KeyframeClip
{
    public static final double SENSOR_HEIGHT_MM = 24.0;

    public final KeyframeChannel<Double> focusDistance = new KeyframeChannel<>("focus_distance", KeyframeFactories.DOUBLE);

    public final KeyframeChannel<Double> aperture = new KeyframeChannel<>("aperture", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> bokehIntensity = new KeyframeChannel<>("bokeh_intensity", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> generalBlur = new KeyframeChannel<>("general_blur", KeyframeFactories.DOUBLE);

    public static final double MIN_APERTURE = 0.5D;
    public static final double MAX_APERTURE = 22.0D;

    public static final int FOCUS_MANUAL = 0;
    public static final int FOCUS_CROSSHAIR = 1;
    public static final int FOCUS_ACTOR = 2;

    public final ValueInt focusMode = new ValueInt("focus_mode", FOCUS_MANUAL, FOCUS_MANUAL, FOCUS_ACTOR);

    public final ValueString focusTargetActor = new ValueString("focus_target_actor", "");

    public final ValueString focusTargetBone = new ValueString("focus_target_bone", "");

    public final ValueBoolean showFocusPlane = new ValueBoolean("show_focus_plane", false);

    public static final double CROSSHAIR_REACH = 512D;

    public final ValueBoolean lockSubjectSize = new ValueBoolean("lock_subject_size", false);
    public final ValuePoint subject = new ValuePoint("subject", new Point(0, 0, 0));
    public final ValueFloat baseSubjectDistance = new ValueFloat("base_subject_distance", 5.0F);

    public final ValueFloat focalLength = new ValueFloat("focal_length", 35.0F);

    public final ValueString trackActor = new ValueString("track_actor", "");
    public final ValueString trackBone = new ValueString("track_bone", "");
    public final ValueInt trackRotation = new ValueInt("track_rotation", CameraMount.ROTATION_FULL, CameraMount.ROTATION_FULL, CameraMount.ROTATION_NONE);

    public final ValueString lookActor = new ValueString("look_actor", "");
    public final ValueString lookBone = new ValueString("look_bone", "");
    public final ValuePoint lookOffset = new ValuePoint("look_offset", new Point(0, 0, 0));

    public ProCameraClip()
    {
        super();

        this.channels = new KeyframeChannel[] {
            this.x, this.y, this.z, this.yaw, this.pitch, this.roll, this.fov, this.distance, this.focusDistance,
            this.aperture, this.bokehIntensity, this.generalBlur
        };

        this.add(this.focusDistance);
        this.add(this.aperture);
        this.add(this.bokehIntensity);
        this.add(this.generalBlur);
        this.add(this.focusMode);
        this.add(this.focusTargetActor);
        this.add(this.focusTargetBone);
        this.add(this.showFocusPlane);
        this.add(this.lockSubjectSize);
        this.add(this.subject);
        this.add(this.baseSubjectDistance);
        this.add(this.focalLength);
        this.add(this.trackActor);
        this.add(this.trackBone);
        this.add(this.trackRotation);
        this.add(this.lookActor);
        this.add(this.lookBone);
        this.add(this.lookOffset);
    }

    public boolean isMounted()
    {
        return !this.trackActor.get().isEmpty() && !this.additive.get();
    }

    public boolean isLooking()
    {
        return !this.lookActor.get().isEmpty() && !this.additive.get();
    }

    public CameraMount resolveMount(Map<String, IEntity> entities, float transition)
    {
        return this.isMounted() ? CameraMount.resolve(entities, this.trackActor.get(), this.trackBone.get(), this.trackRotation.get(), transition) : null;
    }

    public CameraMount resolveLook(Map<String, IEntity> entities, float transition)
    {
        return this.isLooking() ? CameraMount.resolve(entities, this.lookActor.get(), this.lookBone.get(), CameraMount.ROTATION_FULL, transition) : null;
    }

    public void toWorld(Position position, CameraMount mount, CameraMount look)
    {
        float yaw = position.angle.yaw;
        float pitch = position.angle.pitch;
        float roll = position.angle.roll;

        if (mount != null)
        {
            mount.toWorld(position);
        }

        if (look != null)
        {
            Angle angle = look.lookFrom(position.point, this.lookOffset.get());

            position.angle.set(angle.yaw + yaw, angle.pitch + pitch);
            position.angle.roll = roll;
        }
    }

    public void toLocal(Position position, CameraMount mount, CameraMount look)
    {
        Angle angle = look == null ? null : look.lookFrom(position.point, this.lookOffset.get());
        float yaw = position.angle.yaw;
        float pitch = position.angle.pitch;
        float roll = position.angle.roll;

        if (mount != null)
        {
            mount.toLocal(position);
        }

        if (angle != null)
        {
            position.angle.set(MathHelper.wrapDegrees(yaw - angle.yaw), pitch - angle.pitch);
            position.angle.roll = roll;
        }
    }

    public static double fovToFocalLength(double fov)
    {
        double clampedFov = Math.max(1.0, Math.min(179.0, fov));
        double halfRad = Math.toRadians(clampedFov / 2.0);
        return (SENSOR_HEIGHT_MM / 2.0) / Math.tan(halfRad);
    }

    public static double focalLengthToFov(double mm)
    {
        double clampedMm = Math.max(1.0, mm);
        double rad = 2.0 * Math.atan((SENSOR_HEIGHT_MM / 2.0) / clampedMm);
        return Math.toDegrees(rad);
    }

    @Override
    public void fromCamera(Camera camera)
    {
        super.fromCamera(camera);

        double fovDeg = Math.toDegrees(camera.fov);
        this.focalLength.set((float) fovToFocalLength(fovDeg));
        this.focusDistance.insert(0, 5.0D);
    }

    @Override
    public void applyClip(ClipContext context, Position position)
    {
        if (this.isMounted() || this.isLooking())
        {
            this.applyTracked(context, position);
        }
        else
        {
            super.applyClip(context, position);
        }

        float t = context.relativeTick + context.transition;

        if (!this.focusDistance.isEmpty())
        {
            position.focusDistance = this.focusDistance.interpolate(t).floatValue();
        }

        if (this.lockSubjectSize.get())
        {
            Point s = this.subject.get();
            double x0 = this.x.isEmpty() ? position.point.x : this.x.interpolate(0F);
            double y0 = this.y.isEmpty() ? position.point.y : this.y.interpolate(0F);
            double z0 = this.z.isEmpty() ? position.point.z : this.z.interpolate(0F);
            double fov0 = this.fov.isEmpty() ? 70.0 : this.fov.interpolate(0F);

            double d0 = Math.sqrt(
                Math.pow(x0 - s.x, 2) + Math.pow(y0 - s.y, 2) + Math.pow(z0 - s.z, 2)
            );
            if (d0 < 0.05 || this.isMounted())
            {
                d0 = Math.max(0.5, this.baseSubjectDistance.get());
            }

            double dt = Math.sqrt(
                Math.pow(position.point.x - s.x, 2) + Math.pow(position.point.y - s.y, 2) + Math.pow(position.point.z - s.z, 2)
            );
            if (dt < 0.05)
            {
                dt = 0.05;
            }

            double tanHalfFov0 = Math.tan(Math.toRadians(fov0 / 2.0));
            double tanHalfFovT = tanHalfFov0 * (d0 / dt);
            double fovT = Math.toDegrees(2.0 * Math.atan(tanHalfFovT));
            fovT = Math.max(1.0, Math.min(170.0, fovT));

            position.angle.fov = (float) fovT;
        }

        double manual = this.focusDistance.isEmpty() ? position.focusDistance : Math.max(0.1D, this.focusDistance.interpolate(t));

        position.focusDistance = (float) this.resolveFocus(context, position, manual);

        this.collectDepthOfField(context, position, t);
    }

    private void applyTracked(ClipContext context, Position position)
    {
        Map<String, IEntity> entities = context instanceof CameraClipContext camera ? camera.entities : null;
        CameraMount mount = this.resolveMount(entities, context.transition);
        CameraMount look = this.resolveLook(entities, context.transition);
        Position tracked = position.copy();

        if (mount != null)
        {
            tracked.point.set(0D, 0D, 0D);
        }

        tracked.angle.set(0F, 0F);
        tracked.angle.roll = 0F;
        super.applyClip(context, tracked);

        if (this.isMounted() && mount == null)
        {
            position.angle.fov = tracked.angle.fov;

            return;
        }

        if (this.isLooking() && look == null && mount == null)
        {
            position.point.set(tracked.point);
            position.angle.fov = tracked.angle.fov;

            return;
        }

        this.toWorld(tracked, mount, look);
        position.set(tracked);
    }

    private void collectDepthOfField(ClipContext context, Position position, float t)
    {
        boolean hasAperture = !this.aperture.isEmpty();
        boolean hasBlur = !this.generalBlur.isEmpty();

        if (!hasAperture && !hasBlur)
        {
            return;
        }

        double aperture = hasAperture ? Math.max(MIN_APERTURE, Math.min(MAX_APERTURE, this.aperture.interpolate(t))) : MAX_APERTURE;
        double bokeh = this.bokehIntensity.isEmpty() ? 0.5D : Math.max(0D, Math.min(1D, this.bokehIntensity.interpolate(t)));
        double blur = hasBlur ? Math.max(0D, Math.min(1D, this.generalBlur.interpolate(t))) : 0D;
        double focus = position.focusDistance;

        FxClip.getOverlays(context).add(new FxOverlay(FxOverlay.DEPTH_OF_FIELD)
            .set(0, focus)
            .set(1, fovToFocalLength(position.angle.fov))
            .set(2, aperture)
            .set(3, bokeh)
            .set(4, blur));
    }

    public double resolveFocus(ClipContext context, Position position, double manual)
    {
        int mode = this.focusMode.get();

        if (mode == FOCUS_MANUAL)
        {
            return manual;
        }

        Vector3f look = Matrices.rotation(MathUtils.toRad(position.angle.pitch), MathUtils.toRad(-position.angle.yaw - 180));
        Map<String, IEntity> entities = context instanceof CameraClipContext camera ? camera.entities : null;

        if (mode == FOCUS_ACTOR)
        {
            String id = this.focusTargetActor.get();
            IEntity actor = entities == null || id.isEmpty() ? null : entities.get(id);

            if (actor == null)
            {
                return manual;
            }

            double x = Lerps.lerp(actor.getPrevX(), actor.getX(), context.transition);
            double y = Lerps.lerp(actor.getPrevY(), actor.getY(), context.transition) + actor.getEyeHeight();
            double z = Lerps.lerp(actor.getPrevZ(), actor.getZ(), context.transition);
            Vector3d bone = new Vector3d();
            Vector3f rest = actor.getRestEyes(context.transition);

            if (rest != null)
            {
                x += rest.x;
                y += rest.y - actor.getEyeHeight();
                z += rest.z;
            }

            if (actor instanceof IFocusPoint point && point.focusPoint(this.focusTargetBone.get(), context.transition, bone))
            {
                x = bone.x;
                y = bone.y;
                z = bone.z;
            }

            double along = (x - position.point.x) * look.x + (y - position.point.y) * look.y + (z - position.point.z) * look.z;

            return Math.max(0.1D, along);
        }

        World world = null;

        if (entities != null)
        {
            for (IEntity entity : entities.values())
            {
                if (entity.getWorld() != null)
                {
                    world = entity.getWorld();

                    break;
                }
            }
        }

        if (world == null)
        {
            return manual;
        }

        Vec3d from = new Vec3d(position.point.x, position.point.y, position.point.z);
        BlockHitResult hit = RayTracing.rayTrace(world, from, new Vec3d(look.x, look.y, look.z), CROSSHAIR_REACH);

        if (hit == null || hit.getType() == HitResult.Type.MISS)
        {
            return manual;
        }

        return Math.max(0.1D, hit.getPos().distanceTo(from));
    }

    @Override
    public Clip create()
    {
        return new ProCameraClip();
    }
}
