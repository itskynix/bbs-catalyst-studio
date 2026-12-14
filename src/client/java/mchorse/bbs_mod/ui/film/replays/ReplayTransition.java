package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.actions.ActionRelocation;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class ReplayTransition
{
    private static final int MAX_TICKS = 20 * 60 * 15;
    private static final TrackId ROOT_POSE = TrackId.property("", "pose");
    private static final RigMatch EXACT = new RigMatch(true, Set.of());

    public record Motion(Vector3d position, double yaw, double pitch, double headYaw, double bodyYaw, Pose pose) {}
    private record RigMatch(boolean exact, Set<String> bones) {}

    public static boolean supports(Replay replay)
    {
        return replay.form.get() instanceof ModelForm model && !model.model.get().isEmpty() && replay.enabled.get()
            && replay.looping.get() <= 0 && !replay.relative.get() && ReplayTransitionContinuity.supportsAnchors(replay)
            && replay.keyframes.getChannels().stream().allMatch(channel -> channel.getLoops().isEmpty())
            && replay.properties.tracks.entrySet().stream().noneMatch(entry ->
                (ROOT_POSE.equals(entry.getKey()) || isRootBone(entry.getKey())) && !entry.getValue().getLoops().isEmpty());
    }

    public static boolean compatible(Replay source, Replay target)
    {
        return source != target && supports(source) && supports(target)
            && ReplayTransitionContinuity.compatibleAnchors(source, target) && matchRig(source, target) != null;
    }

    private static RigMatch matchRig(Replay source, Replay target)
    {
        ModelForm first = (ModelForm) source.form.get();
        ModelForm second = (ModelForm) target.form.get();

        if (!first.damaged.get() && !second.damaged.get() && first.model.get().equals(second.model.get()))
        {
            return EXACT;
        }

        ModelInstance a = ModelFormRenderer.getModel(first);
        ModelInstance b = ModelFormRenderer.getModel(second);

        return a == null || b == null ? null : matchRig(a.getModel(), b.getModel());
    }

    private static RigMatch matchRig(IModel a, IModel b)
    {
        if (a == b)
        {
            return EXACT;
        }

        if (a.isFacingFlipped() != b.isFacingFlipped() || a.getAllGroupKeys().isEmpty())
        {
            return null;
        }

        Set<String> matching = new HashSet<>();

        for (String name : a.getAllGroupKeys())
        {
            if (sameChain(a, b, name))
            {
                matching.add(name);
            }
        }

        if (matching.isEmpty())
        {
            return null;
        }

        return matching.size() == a.getAllGroupKeys().size() && matching.size() == b.getAllGroupKeys().size()
            ? EXACT : new RigMatch(false, Set.copyOf(matching));
    }

    private static boolean sameChain(IModel a, IModel b, String name)
    {
        for (int depth = 0; name != null && depth <= a.getAllGroupKeys().size(); depth++)
        {
            RigBone first = a.getBone(name);
            RigBone second = b.getBone(name);
            String parent = a.getParentGroupKey(name);

            if (first == null || second == null || first.isRotationInDegrees() != second.isRotationInDegrees()
                || !Objects.equals(parent, b.getParentGroupKey(name))
                || !first.getRestTranslation().equals(second.getRestTranslation(), 1E-4F))
            {
                return false;
            }

            name = parent;
        }

        return name == null;
    }

    private static List<KeyframeChannel<Double>> motionChannels(ReplayKeyframes keys)
    {
        return List.of(keys.x, keys.y, keys.z, keys.yaw, keys.pitch, keys.headYaw, keys.bodyYaw);
    }

    @SuppressWarnings("unchecked")
    private static KeyframeChannel<Pose> poseChannel(Replay replay)
    {
        KeyframeChannel<?> channel = replay.properties.get(ROOT_POSE);

        return channel != null && channel.getFactory() == KeyframeFactories.POSE ? (KeyframeChannel<Pose>) channel : null;
    }

    private static boolean isRootBone(TrackId track)
    {
        return track.is(TrackKind.BONE) && track.formPath().isEmpty();
    }

    private static Motion sample(Replay replay, float tick)
    {
        ReplayKeyframes keys = replay.keyframes;
        Pose fallback = ((ModelForm) replay.form.get()).pose.get();
        KeyframeChannel<Pose> channel = poseChannel(replay);
        Pose pose = channel == null ? fallback.copy() : channel.interpolate(tick, fallback).copy();

        replay.properties.tracks.forEach((track, frames) ->
        {
            if (isRootBone(track) && !frames.isEmpty() && frames.interpolate(tick) instanceof PoseTransform transform)
            {
                pose.getOrCreate(track.subject()).add(transform);
            }
        });

        return new Motion(new Vector3d(keys.x.interpolate(tick), keys.y.interpolate(tick), keys.z.interpolate(tick)), keys.yaw.interpolate(tick),
            keys.pitch.interpolate(tick), keys.headYaw.interpolate(tick), keys.bodyYaw.interpolate(tick), pose);
    }

    private static double angle(double from, double to, double amount)
    {
        return from + MathHelper.wrapDegrees(to - from) * amount;
    }

    static Motion blend(Motion a, Motion b, float t, boolean smooth)
    {
        if (smooth)
        {
            t = t * t * (3F - 2F * t);
        }

        Pose pose = KeyframeFactories.POSE.interpolate(a.pose, a.pose, b.pose, b.pose, Interpolations.LINEAR, t).copy();

        return new Motion(a.position.lerp(b.position, t, new Vector3d()), angle(a.yaw, b.yaw, t),
            a.pitch + (b.pitch - a.pitch) * t, angle(a.headYaw, b.headYaw, t), angle(a.bodyYaw, b.bodyYaw, t), pose);
    }

    public static final class Plan
    {
        public final Replay source;
        public final Replay target;
        public final float exit;
        public final float entry;
        public final float duration;
        private final boolean smooth;
        private final Motion exitPose;
        private final Motion entryPose;
        private final double yawDelta;
        private final boolean align;
        private final float finish;
        private final RigMatch match;
        private final boolean anchored;
        private final Anchor exitAnchor;
        private final Anchor entryAnchor;
        private final World world;
        private final double verticalOffset;

        public Plan(Replay source, Replay target, float exit, float entry, float duration, boolean smooth, boolean align, World world)
        {
            this.source = source;
            this.target = target;
            this.exit = exit;
            this.entry = entry;
            this.duration = duration;
            this.finish = exit + duration + Math.max(0F, Math.max(target.getLastKeyframeTick(), target.actions.calculateDuration()) - entry);
            this.smooth = smooth;
            this.match = matchRig(source, target);
            this.exitPose = ReplayTransition.sample(source, exit);
            this.exitAnchor = ReplayTransitionContinuity.anchorAt(source, exit);
            this.entryAnchor = ReplayTransitionContinuity.anchorAt(target, entry);
            this.anchored = this.exitAnchor.hasTarget();
            this.align = align && !this.anchored;
            this.world = this.anchored ? null : world;
            Motion rawEntry = this.mapTarget(ReplayTransition.sample(target, entry));
            this.yawDelta = this.align ? MathHelper.wrapDegrees(this.exitPose.bodyYaw - rawEntry.bodyYaw) : 0D;
            this.entryPose = rawEntry;
            this.verticalOffset = this.align ? ReplayTransitionGround.offset(this.world, this.exitPose.position, rawEntry.position) : 0D;
        }

        public boolean isPartialRig()
        {
            return !this.match.exact;
        }

        public boolean isAnchored()
        {
            return this.anchored;
        }

        public float end()
        {
            return this.exit + this.duration;
        }

        public float finish()
        {
            return this.finish;
        }

        public boolean canBake()
        {
            return this.finish() <= MAX_TICKS;
        }

        public Motion sample(float tick)
        {
            if (tick <= this.exit)
            {
                return ReplayTransition.sample(this.source, tick);
            }

            if (tick >= this.end())
            {
                return this.clearFloor(this.align(this.mapTarget(ReplayTransition.sample(this.target, this.entry + tick - this.end()))));
            }

            return this.clearFloor(blend(this.exitPose, this.align(this.entryPose), (tick - this.exit) / this.duration, this.smooth));
        }

        public Anchor sampleAnchor(float tick)
        {
            if (tick <= this.exit || !this.anchored)
            {
                return ReplayTransitionContinuity.anchorAt(this.source, Math.min(tick, this.exit));
            }

            if (tick >= this.end())
            {
                return ReplayTransitionContinuity.anchorAt(this.target, this.entry + tick - this.end());
            }

            float t = (tick - this.exit) / this.duration;
            t = this.smooth ? t * t * (3F - 2F * t) : t;

            return KeyframeFactories.ANCHOR.interpolate(this.exitAnchor, this.exitAnchor, this.entryAnchor,
                this.entryAnchor, Interpolations.LINEAR, t);
        }

        private Motion mapTarget(Motion motion)
        {
            if (this.match.exact)
            {
                return motion;
            }

            Pose pose = this.exitPose.pose.copy();

            for (String bone : this.match.bones)
            {
                PoseTransform target = motion.pose.get(bone);

                if (target == null)
                {
                    pose.transforms.remove(bone);
                }
                else
                {
                    pose.getOrCreate(bone).copy(target);
                }
            }

            return new Motion(motion.position, motion.yaw, motion.pitch, motion.headYaw, motion.bodyYaw, pose);
        }

        private Motion align(Motion motion)
        {
            if (!this.align)
            {
                return motion;
            }

            Vector3d point = new Vector3d(motion.position).sub(this.entryPose.position)
                .rotateY(-Math.toRadians(this.yawDelta)).add(this.exitPose.position);
            point.y = motion.position.y + this.verticalOffset;

            return new Motion(point, motion.yaw + this.yawDelta, motion.pitch, motion.headYaw + this.yawDelta,
                motion.bodyYaw + this.yawDelta, motion.pose);
        }

        private Motion clearFloor(Motion motion)
        {
            double y = ReplayTransitionGround.clearFloor(this.world, motion.position);

            if (y == motion.position.y)
            {
                return motion;
            }

            return new Motion(new Vector3d(motion.position.x, y, motion.position.z), motion.yaw,
                motion.pitch, motion.headYaw, motion.bodyYaw, motion.pose);
        }

        public void bake(Replay output, String label)
        {
            output.label.set(label);
            output.category.set(this.source.category.get());
            output.form.set(FormUtils.copy(this.source.form.get()));

            List<KeyframeChannel<Double>> channels = motionChannels(output.keyframes);
            List<KeyframeChannel<Double>> velocity = List.of(output.keyframes.vX, output.keyframes.vY, output.keyframes.vZ);
            KeyframeChannel<Pose> poses = poseTrack(output);
            KeyframeChannel<Anchor> anchors = this.anchored ? ReplayTransitionContinuity.createAnchorTrack(output) : null;
            Motion previous = null;
            Vector3d speed = new Vector3d();
            double yaw = 0D;
            double head = 0D;
            double body = 0D;
            float tick = 0F;
            float lastTick = 0F;

            while (true)
            {
                Motion current = this.sample(tick);

                if (previous == null)
                {
                    yaw = current.yaw;
                    head = current.headYaw;
                    body = current.bodyYaw;
                }
                else
                {
                    yaw = angle(yaw, current.yaw, 1D);
                    head = angle(head, current.headYaw, 1D);
                    body = angle(body, current.bodyYaw, 1D);
                    speed.set(current.position).sub(previous.position).div(tick - lastTick);
                }

                put(channels.get(0), tick, current.position.x);
                put(channels.get(1), tick, current.position.y);
                put(channels.get(2), tick, current.position.z);
                put(channels.get(3), tick, yaw);
                put(channels.get(4), tick, current.pitch);
                put(channels.get(5), tick, head);
                put(channels.get(6), tick, body);
                put(velocity.get(0), tick, speed.x);
                put(velocity.get(1), tick, speed.y);
                put(velocity.get(2), tick, speed.z);

                if (anchors != null)
                {
                    put(anchors, tick, this.sampleAnchor(tick));
                }

                if (previous == null || !BaseType.equals(current.pose.toData(), previous.pose.toData()))
                {
                    if (previous != null && poses.getKeyframes().get(poses.getKeyframes().size() - 1).getTick() < lastTick)
                    {
                        put(poses, lastTick, previous.pose);
                    }

                    put(poses, tick, current.pose);
                }

                if (tick >= this.finish())
                {
                    break;
                }

                previous = current;
                lastTick = tick;
                float next = Math.min(this.finish(), (float) Math.floor(tick) + 1F);
                tick = tick < this.exit ? Math.min(next, this.exit) : tick < this.end() ? Math.min(next, this.end()) : next;
            }

            channels.forEach(KeyframeChannel::sync);
            velocity.forEach(KeyframeChannel::sync);
            poses.sync();

            if (anchors != null)
            {
                anchors.sync();
            }

            Vec3d from = new Vec3d(this.entryPose.position.x, this.entryPose.position.y, this.entryPose.position.z);
            Vector3d alignedEntry = this.align(this.entryPose).position;
            Vec3d to = new Vec3d(alignedEntry.x, alignedEntry.y, alignedEntry.z);

            ReplayTransitionContinuity.bake(this, output, new ActionRelocation(from, to, this.yawDelta));
        }
    }

    @SuppressWarnings("unchecked")
    private static KeyframeChannel<Pose> poseTrack(Replay output)
    {
        return (KeyframeChannel<Pose>) output.properties.register(ROOT_POSE, KeyframeFactories.POSE);
    }

    private static <T> void put(KeyframeChannel<T> channel, float tick, T value)
    {
        Keyframe<T> key = new Keyframe<>("", channel.getFactory(), tick, value);

        key.getInterpolation().setInterp(Interpolations.LINEAR);
        channel.add(key);
    }

    public static void applyPreview(IEntity entity, Plan plan, float tick)
    {
        Motion motion = plan.sample(tick);
        Vector3d point = motion.position;

        entity.setPosition(point.x, point.y, point.z);
        entity.setPrevX(point.x);
        entity.setPrevY(point.y);
        entity.setPrevZ(point.z);
        entity.setYaw((float) motion.yaw);
        entity.setPrevYaw((float) motion.yaw);
        entity.setPitch((float) motion.pitch);
        entity.setPrevPitch((float) motion.pitch);
        entity.setHeadYaw((float) motion.headYaw);
        entity.setPrevHeadYaw((float) motion.headYaw);
        entity.setBodyYaw((float) motion.bodyYaw);
        entity.setPrevBodyYaw((float) motion.bodyYaw);
        ((ModelForm) entity.getForm()).pose.setRuntimeValue(motion.pose);
        entity.getForm().anchor.setRuntimeValue(plan.sampleAnchor(tick));
        ReplayTransitionContinuity.equipment(plan, entity, tick);
    }
}
