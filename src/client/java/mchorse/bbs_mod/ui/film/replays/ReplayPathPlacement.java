package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import org.joml.Vector3d;

import java.util.List;

public class ReplayPathPlacement
{
    public static boolean isSupported(Replay replay)
    {
        return !replay.relative.get()
            && (replay.form.get() == null || !replay.form.get().anchor.get().hasTarget())
            && replay.properties.tracks.values().stream().noneMatch(channel -> channel.getFactory() == KeyframeFactories.ANCHOR && !channel.isEmpty());
    }

    public static Vector3d position(Replay replay, float time)
    {
        ReplayKeyframes keys = replay.keyframes;
        float tick = replay.getTime(time);

        return new Vector3d(keys.x.interpolate(tick), keys.y.interpolate(tick), keys.z.interpolate(tick));
    }

    public static boolean canRotate(Replay replay)
    {
        ReplayKeyframes keys = replay.keyframes;

        return canRotatePair(keys.x, keys.z) && canRotatePair(keys.vX, keys.vZ);
    }

    private static boolean canRotatePair(KeyframeChannel<Double> x, KeyframeChannel<Double> z)
    {
        List<Keyframe<Double>> horizontal = x.getKeyframes();
        List<Keyframe<Double>> depth = z.getKeyframes();

        if (horizontal.size() != depth.size() || !x.getLoops().equals(z.getLoops()))
        {
            return false;
        }

        for (int i = 0; i < horizontal.size(); i++)
        {
            Keyframe<Double> a = horizontal.get(i);
            Keyframe<Double> b = depth.get(i);

            if (a.getTick() != b.getTick() || !isLinear(a) || !isLinear(b))
            {
                return false;
            }
        }

        return true;
    }

    private static boolean isLinear(Keyframe<Double> key)
    {
        return key.getInterpolation().getInterp() == Interpolations.LINEAR
            && key.getDuration() == 0F && key.getMotionShift() == 0F;
    }

    public static void apply(Replay replay, Vector3d origin, Vector3d destination, double degrees)
    {
        ReplayKeyframes keys = replay.keyframes;
        double radians = Math.toRadians(degrees);

        BaseValue.edit(keys, (value) ->
        {
            if (degrees == 0D)
            {
                offset(value.x, destination.x - origin.x);
                offset(value.z, destination.z - origin.z);
            }
            else
            {
                rotatePair(value.x, value.z, origin, destination, radians);
                rotatePair(value.vX, value.vZ, new Vector3d(), new Vector3d(), radians);
                offset(value.yaw, degrees);
                offset(value.headYaw, degrees);
                offset(value.bodyYaw, degrees);
            }

            offset(value.y, destination.y - origin.y);
        });
    }

    private static void rotatePair(KeyframeChannel<Double> x, KeyframeChannel<Double> z, Vector3d origin, Vector3d destination, double radians)
    {
        if (x.isEmpty())
        {
            offset(x, destination.x - origin.x);
            offset(z, destination.z - origin.z);

            return;
        }

        List<Keyframe<Double>> xs = x.getKeyframes();
        List<Keyframe<Double>> zs = z.getKeyframes();
        Vector3d point = new Vector3d();

        for (int i = 0; i < xs.size(); i++)
        {
            Keyframe<Double> a = xs.get(i);
            Keyframe<Double> b = zs.get(i);

            point.set(a.getValue(), origin.y, b.getValue()).sub(origin).rotateY(-radians).add(destination);
            a.setValue(point.x);
            b.setValue(point.z);
        }
    }

    private static void offset(KeyframeChannel<Double> channel, double delta)
    {
        if (delta == 0D)
        {
            return;
        }

        if (channel.isEmpty())
        {
            channel.insert(0F, channel.interpolate(0F) + delta);

            return;
        }

        for (Keyframe<Double> key : channel.getKeyframes())
        {
            key.setValue(key.getValue() + delta);
        }
    }
}
