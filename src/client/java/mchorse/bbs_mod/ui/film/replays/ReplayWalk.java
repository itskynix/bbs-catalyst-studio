package mchorse.bbs_mod.ui.film.replays;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.nav.WalkWorld;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

public final class ReplayWalk
{
    private static final int SEARCH_LIMIT = 512;
    private static final double FLOOR_TOLERANCE = 0.075D;
    private static final double WALK_SPEED = 0.21585D;
    private static final double SPRINT_SPEED = 0.2806D;
    private static final float TURN_TICKS = 4F;

    public record Waypoint(float tick, Vector3d position) {}

    public record Plan(float start, float end, double distance, List<Waypoint> points) {}

    public static int minimumTicks(double distance)
    {
        return Math.max(2, (int) Math.ceil(distance / SPRINT_SPEED));
    }

    public static boolean isSupported(Replay replay)
    {
        return ReplayPathPlacement.isSupported(replay) && replay.looping.get() <= 0
            && channels(replay.keyframes).stream().allMatch(channel -> channel.getLoops().isEmpty());
    }

    private static List<KeyframeChannel<Double>> channels(ReplayKeyframes keys)
    {
        return List.of(keys.x, keys.y, keys.z, keys.yaw, keys.headYaw, keys.bodyYaw, keys.vX, keys.vY, keys.vZ, keys.grounded);
    }

    public static float previousPositionTick(Replay replay, float arrival)
    {
        ReplayKeyframes keys = replay.keyframes;
        float start = -1F;

        for (KeyframeChannel<Double> channel : List.of(keys.x, keys.y, keys.z))
        {
            List<Keyframe<Double>> frames = channel.getKeyframes();

            for (int i = frames.size() - 1; i >= 0; i--)
            {
                float tick = frames.get(i).getTick();

                if (tick < arrival)
                {
                    start = Math.max(start, tick);

                    break;
                }
            }
        }

        return start;
    }

    public static Plan plan(World world, Vector3d origin, Vector3d target, float start, float end)
    {
        if (world == null || start < 0F || start >= end || !origin.isFinite() || !target.isFinite()
            || Math.abs(target.x - origin.x) > 40D || Math.abs(target.z - origin.z) > 40D
            || origin.distanceSquared(target) < 1E-8D
            || !isStanding(world, origin) || !isStanding(world, target))
        {
            return null;
        }

        if (canTraverse(world, origin, target))
        {
            List<Vector3d> positions = List.of(new Vector3d(origin), new Vector3d(target));

            return sampleRoute(positions, new double[] {0D, origin.distance(target)}, start, end);
        }

        WalkWorld.Route route = WalkWorld.path(world, origin.x, origin.y, origin.z, target.x, target.z, SEARCH_LIMIT,
            (from, to) -> canTraverse(world, new Vector3d(from[0], from[1], from[2]), new Vector3d(to[0], to[1], to[2])));

        if (!route.complete() || route.points().isEmpty())
        {
            return null;
        }

        List<Vector3d> positions = new ArrayList<>();

        positions.add(new Vector3d(origin));

        for (double[] point : route.points())
        {
            addPosition(positions, new Vector3d(point[0], point[2], point[1]));
        }

        addPosition(positions, new Vector3d(target));

        double[] distances = new double[positions.size()];

        for (int i = 1; i < positions.size(); i++)
        {
            Vector3d a = positions.get(i - 1);
            Vector3d b = positions.get(i);

            if (!canTraverse(world, a, b))
            {
                return null;
            }

            distances[i] = distances[i - 1] + a.distance(b);
        }

        return sampleRoute(positions, distances, start, end);
    }

    private static Plan sampleRoute(List<Vector3d> positions, double[] distances, float start, float end)
    {
        int last = positions.size() - 1;
        double distance = distances[last];
        float walk = (float) Math.min((double) end - start, Math.ceil(distance / WALK_SPEED));
        float departure = end - walk;
        List<Waypoint> points = new ArrayList<>();
        float previous = Float.NEGATIVE_INFINITY;

        if (departure > start)
        {
            points.add(new Waypoint(start, new Vector3d(positions.get(0))));
            previous = start;
        }

        if (departure - TURN_TICKS > start)
        {
            points.add(new Waypoint(departure - TURN_TICKS, new Vector3d(positions.get(0))));
            previous = departure - TURN_TICKS;
        }

        for (int i = 0; i <= last; i++)
        {
            float tick = i == last ? end : (float) (departure + walk * distances[i] / distance);

            if (tick <= previous)
            {
                return null;
            }

            points.add(new Waypoint(tick, new Vector3d(positions.get(i))));
            previous = tick;
        }

        return new Plan(start, end, distance, points);
    }

    private static void addPosition(List<Vector3d> positions, Vector3d position)
    {
        if (positions.get(positions.size() - 1).distanceSquared(position) > 1E-12D)
        {
            positions.add(position);
        }
    }

    public static boolean isStanding(World world, Vector3d point)
    {
        return world.isChunkLoaded(BlockPos.ofFloored(point.x, point.y, point.z))
            && Math.abs(WalkWorld.floor(world, point.x, point.y, point.z) - point.y) <= FLOOR_TOLERANCE;
    }

    private static boolean canTraverse(World world, Vector3d a, Vector3d b)
    {
        Vector3d point = new Vector3d();
        int steps = Math.max(1, (int) Math.ceil(a.distance(b) / 0.18D));

        for (int i = 1; i <= steps; i++)
        {
            a.lerp(b, i / (double) steps, point);

            if (!world.isChunkLoaded(BlockPos.ofFloored(point.x, point.y, point.z))
                || !WalkWorld.fits(world, point.x, point.y, point.z)
                || !(Math.abs(WalkWorld.floor(world, point.x, point.y, point.z) - point.y) <= 0.6D))
            {
                return false;
            }
        }

        return true;
    }

    public static boolean isStillTraversable(World world, Plan plan)
    {
        if (world == null || !isStanding(world, plan.points.get(0).position)
            || !isStanding(world, plan.points.get(plan.points.size() - 1).position))
        {
            return false;
        }

        for (int i = 1; i < plan.points.size(); i++)
        {
            if (!canTraverse(world, plan.points.get(i - 1).position, plan.points.get(i).position))
            {
                return false;
            }
        }

        return true;
    }

    public static void apply(Replay replay, Plan plan)
    {
        BaseValue.edit(replay.keyframes, (keys) -> write(keys, plan));
    }

    public static void write(ReplayKeyframes keys, Plan plan)
    {
        List<KeyframeChannel<Double>> edited = channels(keys);
        double yaw = keys.bodyYaw.interpolate(plan.start);

        for (KeyframeChannel<Double> channel : edited)
        {
            channel.getAllTyped().removeIf(key -> key.getTick() >= plan.start && key.getTick() <= plan.end);
        }

        List<Waypoint> points = plan.points;

        for (int i = 0; i < points.size(); i++)
        {
            Waypoint point = points.get(i);
            Vector3d velocity = new Vector3d();

            if (i + 1 < points.size() && !point.position.equals(points.get(i + 1).position))
            {
                Waypoint next = points.get(i + 1);
                velocity.set(next.position).sub(point.position).div(next.tick - point.tick);

                if (velocity.x != 0D || velocity.z != 0D)
                {
                    double direction = Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
                    yaw += MathHelper.wrapDegrees(direction - yaw);
                }
            }

            put(keys.x, point.tick, point.position.x);
            put(keys.y, point.tick, point.position.y);
            put(keys.z, point.tick, point.position.z);
            put(keys.yaw, point.tick, yaw);
            put(keys.headYaw, point.tick, yaw);
            put(keys.bodyYaw, point.tick, yaw);
            put(keys.vX, point.tick, velocity.x, Interpolations.CONST);
            put(keys.vY, point.tick, velocity.y, Interpolations.CONST);
            put(keys.vZ, point.tick, velocity.z, Interpolations.CONST);
            put(keys.grounded, point.tick, 1D, Interpolations.CONST);
        }

        for (KeyframeChannel<Double> channel : edited)
        {
            channel.sort();
        }
    }

    private static void put(KeyframeChannel<Double> channel, float tick, double value)
    {
        put(channel, tick, value, Interpolations.LINEAR);
    }

    private static void put(KeyframeChannel<Double> channel, float tick, double value, IInterp interp)
    {
        Keyframe<Double> key = new Keyframe<>("", channel.getFactory(), tick, value);

        key.getInterpolation().setInterp(interp);
        channel.add(key);
    }
}
