package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.pose.Pose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CineMovementEngine
{
    public static final int STEP_TICKS = 5;

    public static final double WALK_SPEED = 0.2D;

    public static double[] position(Replay replay, float tick)
    {
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        double dx = player == null ? 0D : player.getX();
        double dy = player == null ? 0D : player.getY();
        double dz = player == null ? 0D : player.getZ();
        float dyaw = player == null ? 0F : player.getYaw();

        return new double[] {
            replay.keyframes.x.isEmpty() ? dx : replay.keyframes.x.interpolate(tick, dx),
            replay.keyframes.y.isEmpty() ? dy : replay.keyframes.y.interpolate(tick, dy),
            replay.keyframes.z.isEmpty() ? dz : replay.keyframes.z.interpolate(tick, dz),
            replay.keyframes.bodyYaw.isEmpty() ? (replay.keyframes.yaw.isEmpty() ? dyaw : replay.keyframes.yaw.interpolate(tick, (double) dyaw)) : replay.keyframes.bodyYaw.interpolate(tick, (double) dyaw)
        };
    }

    private static final CineEasingSpec LINEAR_SPEC = CineEasingSpec.of(Interpolations.LINEAR);

    public static IInterp easing(String name)
    {
        return parseEasing(name).interp();
    }

    public static CineEasingSpec parseEasing(String text)
    {
        return CineEasingSpec.parseOrDefault(text, LINEAR_SPEC);
    }

    public static void setPosition(Replay replay, float tick, double x, double y, double z)
    {
        setPosition(replay, tick, x, y, z, "linear");
    }

    public static void setPosition(Replay replay, float tick, double x, double y, double z, String easing)
    {
        double[] current = position(replay, tick);
        double finalY = Double.isNaN(y) ? CineWorldScanner.groundY(x, z, current[1]) : y;
        CineEasingSpec spec = parseEasing(easing);

        BaseValue.edit(replay, v ->
        {
            insert(replay.keyframes.x, tick, x, spec);
            insert(replay.keyframes.y, tick, finalY, spec);
            insert(replay.keyframes.z, tick, z, spec);
        });
    }

    public static void turnTo(Replay replay, float tick, double yaw, int duration, String easing)
    {
        double from = position(replay, tick)[3];
        double to = from + CineWorldScanner.wrap((float) (yaw - from));
        CineEasingSpec spec = parseEasing(easing == null || easing.isEmpty() ? "sine_inout" : easing);

        BaseValue.edit(replay, v ->
        {
            insertYaw(replay, tick, from, spec);
            insertYaw(replay, tick + Math.max(1, duration), to, spec);
        });
    }

    public static void walkForward(Replay replay, float tick, double blocks, int duration, String easing)
    {
        double[] p = position(replay, tick);
        double rad = Math.toRadians(p[3]);

        walkTo(replay, tick, p[0] - Math.sin(rad) * blocks, p[2] + Math.cos(rad) * blocks, duration, easing);
    }

    public static float walkTo(Replay replay, float tick, double tx, double tz, int duration, String easing)
    {
        double[] p = position(replay, tick);
        double dx = tx - p[0];
        double dz = tz - p[2];
        double length = Math.sqrt(dx * dx + dz * dz);
        int total = Math.max(1, duration);

        if (length < 0.01D) return tick;

        double yaw = p[3] + CineWorldScanner.wrap((float) (Math.toDegrees(Math.atan2(-dx, dz)) - p[3]));
        CineEasingSpec move = parseEasing(easing);
        int steps = Math.max(1, total / STEP_TICKS);

        double[][] points = new double[steps + 1][];
        points[0] = new double[] {p[0], p[1], p[2], 0};
        int reached = 0;

        for (int i = 1; i <= steps; i++)
        {
            double f = (double) i / steps;
            double x = p[0] + dx * f;
            double z = p[2] + dz * f;
            double ground = CineWorldScanner.groundY(x, z, points[i - 1][1]);

            if (!CineWorldScanner.canWalk(x, z, points[i - 1][1], ground))
            {
                break;
            }

            points[i] = new double[] {x, ground, z, Math.round(total * f)};
            reached = i;
        }

        int last = reached;
        double turnTicks = Math.min(6, total);

        BaseValue.edit(replay, v ->
        {
            insertYaw(replay, tick, p[3], CineEasingSpec.of(Interpolations.SINE_INOUT));
            insertYaw(replay, (float) (tick + turnTicks), yaw, CineEasingSpec.of(Interpolations.LINEAR));

            for (int i = 0; i <= last; i++)
            {
                double[] point = points[i];
                float at = tick + (float) point[3];
                CineEasingSpec spec = i == 0 || i == last ? move : CineEasingSpec.of(Interpolations.LINEAR);

                insert(replay.keyframes.x, at, point[0], spec);
                insert(replay.keyframes.y, at, point[1], spec);
                insert(replay.keyframes.z, at, point[2], spec);
            }

            insertYaw(replay, tick + (float) points[last][3], yaw, CineEasingSpec.of(Interpolations.LINEAR));
        });

        float end = tick + (float) points[last][3];
        walkCycle(replay, tick, end);

        return end;
    }

    public static final int HALF_STEP = 8;

    public static final float LEG_SWING = 0.55F;
    public static final float ARM_SWING = 0.35F;

    public static void walkCycle(Replay replay, float from, float to)
    {
        if (to - from < 2F) return;

        KeyframeChannel<Pose> channel;
        try
        {
            channel = poseChannel(replay, true);
        }
        catch (RuntimeException e)
        {
            return;
        }
        if (channel == null) return;

        BaseValue.edit(replay, v ->
        {
            for (int i = channel.getKeyframes().size() - 1; i >= 0; i--)
            {
                float t = channel.get(i).getTick();
                if (t > from && t < to) channel.remove(i);
            }

            insertPose(channel, from, 0F);

            int phase = 0;
            for (float t = from + HALF_STEP; t < to - HALF_STEP / 2F; t += HALF_STEP)
            {
                insertPose(channel, t, phase % 2 == 0 ? 1F : -1F);
                phase++;
            }

            insertPose(channel, to, 0F);
        });
    }

    private static void insertPose(KeyframeChannel<Pose> channel, float tick, float wave)
    {
        insertPose(channel, tick, wave, CineEasingSpec.of(Interpolations.SINE_INOUT));
    }

    private static void insertPose(KeyframeChannel<Pose> channel, float tick, float wave, CineEasingSpec spec)
    {
        Pose pose = new Pose();

        pose.getOrCreate("right_leg").rotate.x = LEG_SWING * wave;
        pose.getOrCreate("left_leg").rotate.x = -LEG_SWING * wave;
        pose.getOrCreate("right_arm").rotate.x = -ARM_SWING * wave;
        pose.getOrCreate("left_arm").rotate.x = ARM_SWING * wave;

        int index = channel.insert(tick, pose);
        if (index >= 0 && index < channel.getKeyframes().size())
        {
            spec.applyTo(channel.get(index));
        }
    }

    public static void goToBlock(Replay replay, float tick, String keyword, int duration, String easing)
    {
        double[] p = position(replay, tick);
        BlockPos target = CineWorldScanner.findNearest(p[0], p[1], p[2], 12, keyword);

        if (target == null)
        {
            throw new IllegalArgumentException("No '" + keyword + "' block within 12 blocks of the actor.");
        }

        double cx = target.getX() + 0.5D;
        double cz = target.getZ() + 0.5D;
        double dx = cx - p[0];
        double dz = cz - p[2];
        double length = Math.max(0.001D, Math.sqrt(dx * dx + dz * dz));
        double stop = Math.max(0D, length - 1.1D);

        float end = walkTo(replay, tick, p[0] + dx / length * stop, p[2] + dz / length * stop, duration, easing);
        double faceYaw = Math.toDegrees(Math.atan2(-dx, dz));

        turnTo(replay, end, faceYaw, 6, "sine_inout");
    }

    @SuppressWarnings("unchecked")
    public static KeyframeChannel<Pose> poseChannel(Replay replay, boolean overlay)
    {
        Form form = replay == null ? null : replay.form.get();
        if (form == null) return null;

        return (KeyframeChannel<Pose>) replay.properties.getOrCreate(form, TrackId.property(FormUtils.getPath(form), overlay ? "pose_overlay" : "pose"));
    }

    private static void insertYaw(Replay replay, float tick, double yaw, IInterp interp)
    {
        insertYaw(replay, tick, yaw, CineEasingSpec.of(interp));
    }

    private static void insertYaw(Replay replay, float tick, double yaw, CineEasingSpec spec)
    {
        insert(replay.keyframes.yaw, tick, yaw, spec);
        insert(replay.keyframes.headYaw, tick, yaw, spec);
        insert(replay.keyframes.bodyYaw, tick, yaw, spec);
    }

    private static void insert(KeyframeChannel<Double> channel, float tick, double value, IInterp interp)
    {
        insert(channel, tick, value, CineEasingSpec.of(interp));
    }

    private static void insert(KeyframeChannel<Double> channel, float tick, double value, CineEasingSpec spec)
    {
        int index = channel.insert(tick, value);
        if (index >= 0 && index < channel.getKeyframes().size())
        {
            spec.applyTo(channel.get(index));
        }
    }
}
