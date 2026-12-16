package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.BBSSettings;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DanceRetargeter
{
    private static final int ANCHOR = 0;
    private static final int BODY = 1;
    private static final int CHEST = 2;
    private static final int HEAD = 3;
    private static final int LEFT_ARM = 4;
    private static final int RIGHT_ARM = 6;
    private static final int LEFT_LEG = 8;
    private static final int RIGHT_LEG = 10;

    private static final double ARM_TURN = Math.toRadians(100D);
    private static final double LEG_TURN = Math.toRadians(60D);
    private static final double NECK = Math.toRadians(80D);
    private static final double TURNED = 0.75D;
    private static final double SLACK = 0.92D;
    private static final double FOV = Math.toRadians(DanceCameraSolver.FOV);
    private static final double CAMERA_HEIGHT = 1.3D;
    private static final int ORIGIN_SAMPLES = 12;
    private static final double JUMP_FLOOR = 0.05D;
    private static final double JUMP_MAX = 1.5D;
    private static final int JUMP_WINDOW = 20;
    private static final int SETTLE = 14;
    private static final int LEG_GAP = 6;
    private static final int LEG_FADE = 8;
    private static final double[] LEGS = {0.42D, 0.40D};
    private static final double AIR_FLOOR = 0.045D;
    private static final int AIR_WINDOW = 20;
    private static final int AIR_GAP = 3;

    private static final int[][] BONES = {
        {5, 7, 29}, {7, 9, 26}, {6, 8, 29}, {8, 10, 26},
        {11, 13, 42}, {13, 15, 40}, {12, 14, 42}, {14, 16, 40}
    };

    private static final int[] PARENTS = {-1, ANCHOR, BODY, CHEST, CHEST, LEFT_ARM, CHEST, RIGHT_ARM, BODY, LEFT_LEG, BODY, RIGHT_LEG};

    private static final double[][] LENGTHS = {
        {5, 6, 0.36}, {5, 7, 0.29}, {6, 8, 0.29}, {7, 9, 0.26}, {8, 10, 0.26},
        {11, 13, 0.42}, {12, 14, 0.42}, {13, 15, 0.40}, {14, 16, 0.40}
    };

    public static DanceMotion retarget(List<DanceFrame> frames, Matrix3d[] rest, double[] turns, boolean walk)
    {
        return retarget(frames, rest, turns, walk, null);
    }

    static DanceMotion retarget(List<DanceFrame> frames, Matrix3d[] rest, double[] turns, boolean walk, DanceOcclusion occlusion)
    {
        boolean advanced = occlusion != null;
        int count = frames.size();
        List<Integer> cuts = new ArrayList<>();

        for (int i = 0; i < count; i++)
        {
            if (i == 0 || frames.get(i).cut)
            {
                cuts.add(i);
            }
        }

        cuts.add(count);

        double[] scales = scales(frames, advanced);

        if (scales == null)
        {
            return null;
        }

        double[] reach = reach(frames, cuts, advanced);
        Vector3d[][] points = points(frames, cuts, scales, reach, advanced);
        double[] facing = facing(frames, cuts, reach);

        lift(frames, points, cuts, facing, occlusion == null ? hidden(frames) : null);

        if (occlusion != null)
        {
            occlusion.resolve(points);
        }

        if (advanced)
        {
            boolean guessMissing = BBSSettings.danceLegGuess == null || BBSSettings.danceLegGuess.get();

            for (int shot = 0; shot < cuts.size() - 1; shot++)
            {
                guessLegs(frames, points, cuts.get(shot), cuts.get(shot + 1), true, guessMissing);
            }
        }

        Matrix3d[][] worlds = new Matrix3d[count][];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            pose(frames, points, facing, turns, travel(frames, points, cuts), worlds, cuts.get(shot), cuts.get(shot + 1), occlusion);
        }

        Matrix3d[][] smoothed = new Matrix3d[count][];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            smooth(worlds, smoothed, cuts.get(shot), cuts.get(shot + 1));
        }

        if (occlusion != null)
        {
            for (int i = 0; i < count; i++)
            {
                Matrix3d[] world = smoothed[i];

                constrain(world, LEFT_ARM, -1D, 150D);
                constrain(world, RIGHT_ARM, -1D, 150D);
                constrain(world, LEFT_LEG, 1D, 155D);
                constrain(world, RIGHT_LEG, 1D, 155D);
                holdBehind(world, LEFT_ARM, turns[i], occlusion.coverage(i, 9));
                holdBehind(world, RIGHT_ARM, turns[i], occlusion.coverage(i, 10));
            }
        }

        double[] travel = walk ? travel(frames, points, cuts) : new double[count];
        double[] depth = walk ? depth(frames, cuts, reach, advanced) : new double[count];
        double[] heights = walk ? (advanced ? footAir(frames, cuts, reach) : heights(frames, cuts, reach)) : null;

        DanceMotion motion = local(smoothed, rest, cuts, turns, travel, depth, heights, walk, advanced);

        if (walk)
        {
            double[] origin = origin(frames, cuts, reach, advanced);

            motion.originX = origin[0];
            motion.originDistance = origin[1];
        }

        for (int shot = 1; shot < cuts.size() - 1; shot++)
        {
            motion.cut[cuts.get(shot)] = true;
        }

        return motion;
    }

    public static void place(DanceMotion motion, Matrix3d[] rest, double[] turns, double side, double away)
    {
        Matrix3d inverse = new Matrix3d(rest[ANCHOR]).transpose();

        for (int i = 0; i < motion.length(); i++)
        {
            Vector3d moved = new Matrix3d().rotationY(turns[i]).transform(new Vector3d(side, 0D, -away));
            Vector3d offset = inverse.transform(new Vector3d(moved));

            motion.anchor[i].add((float) offset.x, (float) offset.y, (float) offset.z);

            for (Vector3d point : motion.points[i])
            {
                if (point != null)
                {
                    point.add(moved);
                }
            }
        }
    }

    private static double focal(DanceFrame frame, boolean advanced)
    {
        double base = advanced && frame.width > 0F ? Math.min(frame.width, frame.height) : frame.height;

        return base / 2D / Math.tan(FOV / 2D);
    }

    private static double[] origin(List<DanceFrame> frames, List<Integer> cuts, double[] reach, boolean advanced)
    {
        double[] origin = {Double.NaN, Double.NaN};
        int end = cuts.get(1);
        double focal = focal(frames.get(0), advanced);
        double[] distance = distances(frames, 0, end, focal, reach, advanced);
        List<Double> sides = new ArrayList<>();
        List<Double> aways = new ArrayList<>();

        for (int i = 0; i < end && sides.size() < ORIGIN_SAMPLES; i++)
        {
            DanceFrame frame = frames.get(i);
            double sum = 0D;
            int count = 0;

            if (!frame.found || reach[i] <= 0D || distance[i] <= 0D)
            {
                continue;
            }

            for (int joint : new int[] {5, 6, 11, 12})
            {
                if (frame.valid[joint])
                {
                    sum += frame.x[joint];
                    count += 1;
                }
            }

            if (count > 0)
            {
                sides.add((sum / count - frame.width / 2D) * reach[i]);
                aways.add(distance[i]);
            }
        }

        if (!sides.isEmpty())
        {
            origin[0] = median(sides);
            origin[1] = median(aways);
        }

        return origin;
    }

    static boolean validJoint(DanceFrame frame, int joint, boolean advanced)
    {
        if (frame == null || !frame.found || !frame.valid[joint])
        {
            return false;
        }

        if (!advanced)
        {
            return true;
        }

        if (joint == 13 || joint == 14)
        {
            return !clippedKnee(frame, joint - 13);
        }

        if (joint == 15 || joint == 16)
        {
            int side = joint - 15;

            return !clippedKnee(frame, side) && !clippedAnkle(frame, side);
        }

        return true;
    }

    private static boolean clippedKnee(DanceFrame frame, int side)
    {
        int hip = 11 + side;
        int knee = 13 + side;

        if (!frame.found || frame.height <= 0F || !frame.valid[knee] || frame.y[knee] < frame.height * 0.93F)
        {
            return false;
        }

        if (frame.y[knee] >= frame.height - Math.max(8F, frame.height * 0.012F))
        {
            return true;
        }

        if (!frame.valid[hip])
        {
            return frame.y[knee] >= frame.height * 0.96F;
        }

        double thigh = Math.hypot(frame.x[knee] - frame.x[hip], frame.y[knee] - frame.y[hip]);

        if ((frame.valid[5] || frame.valid[6]) && (frame.valid[11] || frame.valid[12]))
        {
            double sx = frame.valid[5] && frame.valid[6] ? (frame.x[5] + frame.x[6]) * 0.5D : frame.valid[5] ? frame.x[5] : frame.x[6];
            double sy = frame.valid[5] && frame.valid[6] ? (frame.y[5] + frame.y[6]) * 0.5D : frame.valid[5] ? frame.y[5] : frame.y[6];
            double hx = frame.valid[11] && frame.valid[12] ? (frame.x[11] + frame.x[12]) * 0.5D : frame.valid[11] ? frame.x[11] : frame.x[12];
            double hy = frame.valid[11] && frame.valid[12] ? (frame.y[11] + frame.y[12]) * 0.5D : frame.valid[11] ? frame.y[11] : frame.y[12];
            double torso = Math.hypot(sx - hx, sy - hy);

            if (torso > 8D && thigh < torso * 0.58D)
            {
                return true;
            }
        }

        return false;
    }

    private static boolean clippedAnkle(DanceFrame frame, int side)
    {
        int hip = 11 + side;
        int knee = 13 + side;
        int ankle = 15 + side;

        if (!frame.found || frame.height <= 0F || !frame.valid[ankle] || frame.y[ankle] < frame.height * 0.93F)
        {
            return false;
        }

        if (clippedKnee(frame, side) || !frame.valid[knee])
        {
            return true;
        }

        boolean border = frame.y[ankle] >= frame.height - Math.max(10F, frame.height * 0.018F);
        double shin = Math.hypot(frame.x[ankle] - frame.x[knee], frame.y[ankle] - frame.y[knee]);

        if (frame.valid[hip])
        {
            double thigh = Math.hypot(frame.x[knee] - frame.x[hip], frame.y[knee] - frame.y[hip]);

            if (thigh > 8D)
            {
                return shin < thigh * 0.78D || (border && shin < thigh * 0.88D);
            }
        }

        return border;
    }

    private static double[] scales(List<DanceFrame> frames, boolean advanced)
    {
        int count = frames.size();
        double[] scales = new double[count];
        boolean[] known = new boolean[count];
        boolean any = false;

        for (int i = 0; i < count; i++)
        {
            DanceFrame frame = frames.get(i);
            List<Double> estimates = new ArrayList<>();

            for (double[] length : LENGTHS)
            {
                int a = (int) length[0];
                int b = (int) length[1];
                double flat = Math.hypot(frame.x[a] - frame.x[b], frame.y[a] - frame.y[b]);
                double depth = frame.z[a] - frame.z[b];
                double rest = length[2] * length[2] - depth * depth;

                if (validJoint(frame, a, advanced) && validJoint(frame, b, advanced) && flat > 8D && rest > 0D)
                {
                    estimates.add(Math.sqrt(rest) / flat);
                }
            }

            double shoulders = Math.hypot(frame.x[5] - frame.x[6], frame.y[5] - frame.y[6]);

            if (!frame.valid[11] && !frame.valid[12] && frame.valid[5] && frame.valid[6] && shoulders > 8D)
            {
                double depth = frame.z[5] - frame.z[6];
                double rest = LENGTHS[0][2] * LENGTHS[0][2] - depth * depth;

                estimates.clear();
                estimates.add(Math.max(Math.sqrt(Math.max(0D, rest)), LENGTHS[0][2] * 0.85D) / shoulders);
            }

            if (!estimates.isEmpty())
            {
                scales[i] = median(estimates);
                known[i] = true;
                any = true;
            }
        }

        if (!any)
        {
            return null;
        }

        fill(scales, known, 0, count);

        return scales;
    }

    private static Vector3d[][] points(List<DanceFrame> frames, List<Integer> cuts, double[] scales, double[] reach, boolean advanced)
    {
        int count = frames.size();
        Vector3d[][] points = new Vector3d[count][DanceFrame.JOINTS];
        DanceFrame last = null;

        for (DanceFrame frame : frames)
        {
            if (frame.found)
            {
                last = frame;

                break;
            }
        }

        DanceFrame[] sources = new DanceFrame[count];

        for (int i = 0; i < count; i++)
        {
            if (frames.get(i).found)
            {
                last = frames.get(i);
            }

            sources[i] = last;
        }

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            List<Double> values = new ArrayList<>();

            for (int i = start; i < end; i++)
            {
                values.add(scales[i]);
            }

            double scale = median(values);
            double[] near = nearness(reach, start, end);

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                double[][] axes = new double[3][count];
                boolean[] good = new boolean[count];
                boolean any = false;

                for (int i = start; i < end; i++)
                {
                    DanceFrame source = sources[i];

                    axes[0][i] = (source.x[joint] - source.width / 2D) * scale * near[i - start];
                    axes[1][i] = -(source.y[joint] - source.height / 2D) * scale * near[i - start];
                    axes[2][i] = -source.z[joint];
                    good[i] = validJoint(frames.get(i), joint, advanced);
                    any |= good[i];
                }

                if (any)
                {
                    for (double[] axis : axes)
                    {
                        fill(axis, good, start, end);
                    }
                }

                for (int i = start; i < end; i++)
                {
                    points[i][joint] = new Vector3d(axes[0][i], axes[1][i], axes[2][i]);
                }

                for (int i = start + 1; i < end - 1; i++)
                {
                    points[i][joint] = new Vector3d(
                        0.15D * axes[0][i - 1] + 0.7D * axes[0][i] + 0.15D * axes[0][i + 1],
                        0.15D * axes[1][i - 1] + 0.7D * axes[1][i] + 0.15D * axes[1][i + 1],
                        0.15D * axes[2][i - 1] + 0.7D * axes[2][i] + 0.15D * axes[2][i + 1]
                    );
                }
            }

            if (!advanced && (BBSSettings.danceLegGuess == null || BBSSettings.danceLegGuess.get()))
            {
                guessLegs(frames, points, start, end, false, true);
            }
        }

        return points;
    }

    private static void guessLegs(List<DanceFrame> frames, Vector3d[][] points, int start, int end, boolean advanced, boolean guessMissing)
    {
        int length = end - start;

        for (int side = 0; side < 2; side++)
        {
            int hip = 11 + side;
            int knee = 13 + side;
            int ankle = 15 + side;
            boolean[] seenKnee = new boolean[length];
            boolean[] seenAnkle = new boolean[length];

            for (int i = 0; i < length; i++)
            {
                DanceFrame frame = frames.get(start + i);

                if (guessMissing)
                {
                    seenKnee[i] = frame.found && validJoint(frame, hip, advanced) && validJoint(frame, knee, advanced);
                    seenAnkle[i] = frame.found && validJoint(frame, knee, advanced) && validJoint(frame, ankle, advanced);
                }
                else
                {
                    seenKnee[i] = !frame.found || !frame.valid[knee] || validJoint(frame, knee, advanced);
                    seenAnkle[i] = !frame.found || !frame.valid[ankle] || validJoint(frame, ankle, advanced);
                }
            }

            double[] trustKnee = legTrust(seenKnee);
            double[] trustAnkle = legTrust(seenAnkle);

            for (int i = 0; i < length; i++)
            {
                Vector3d[] frame = points[start + i];
                Vector3d down = new Vector3d(frame[hip]).add(0D, -LEGS[0], 0D);

                if (trustKnee[i] < 1D)
                {
                    frame[knee] = new Vector3d(down).lerp(frame[knee], trustKnee[i]);
                }

                if (trustAnkle[i] < 1D)
                {
                    Vector3d thigh = new Vector3d(frame[knee]).sub(frame[hip]);
                    Vector3d direction = thigh.lengthSquared() > 1.0E-8D ? thigh.normalize() : new Vector3d(0D, -1D, 0D);
                    Vector3d straight = new Vector3d(frame[knee]).add(direction.mul(LEGS[1]));

                    frame[ankle] = new Vector3d(straight).lerp(frame[ankle], trustAnkle[i]);
                }
            }
        }
    }

    private static double[] legTrust(boolean[] seen)
    {
        int length = seen.length;
        int[] before = new int[length];
        int[] after = new int[length];
        double[] trust = new double[length];
        int last = -1;

        for (int i = 0; i < length; i++)
        {
            last = seen[i] ? i : last;
            before[i] = last < 0 ? Integer.MAX_VALUE : i - last;
        }

        last = -1;

        for (int i = length - 1; i >= 0; i--)
        {
            last = seen[i] ? i : last;
            after[i] = last < 0 ? Integer.MAX_VALUE : last - i;
        }

        for (int i = 0; i < length; i++)
        {
            if (seen[i])
            {
                trust[i] = 1D;

                continue;
            }

            boolean between = before[i] != Integer.MAX_VALUE && after[i] != Integer.MAX_VALUE;

            if (between && (long) before[i] + after[i] - 1L <= LEG_GAP)
            {
                trust[i] = 1D;
            }
            else
            {
                int near = Math.min(before[i], after[i]);

                trust[i] = near == Integer.MAX_VALUE ? 0D : Math.max(0D, 1D - near / (double) LEG_FADE);
            }
        }

        return trust;
    }

    private static double[] reach(List<DanceFrame> frames, List<Integer> cuts, boolean advanced)
    {
        int count = frames.size();
        double[] reach = new double[count];
        boolean[] known = new boolean[count];
        double[][] ratios = new double[count][LENGTHS.length];

        for (int i = 0; i < count; i++)
        {
            DanceFrame frame = frames.get(i);

            for (int bone = 0; bone < LENGTHS.length; bone++)
            {
                int a = (int) LENGTHS[bone][0];
                int b = (int) LENGTHS[bone][1];
                double flat = Math.hypot(frame.x[a] - frame.x[b], frame.y[a] - frame.y[b]);

                ratios[i][bone] = validJoint(frame, a, advanced) && validJoint(frame, b, advanced) && flat > 8D ? LENGTHS[bone][2] / flat : Double.NaN;
            }
        }

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            double[] lowest = new double[LENGTHS.length];
            List<Double> lows = new ArrayList<>();

            for (int bone = 0; bone < LENGTHS.length; bone++)
            {
                List<Double> values = new ArrayList<>();

                for (int i = start; i < end; i++)
                {
                    if (!Double.isNaN(ratios[i][bone]))
                    {
                        values.add(ratios[i][bone]);
                    }
                }

                lowest[bone] = values.size() >= 5 ? percentile(values, 0.1D) : Double.NaN;

                if (!Double.isNaN(lowest[bone]))
                {
                    lows.add(lowest[bone]);
                }
            }

            double common = lows.isEmpty() ? Double.NaN : median(lows);

            for (int i = start; i < end; i++)
            {
                double best = Double.MAX_VALUE;

                for (int bone = 0; bone < LENGTHS.length; bone++)
                {
                    if (!Double.isNaN(ratios[i][bone]) && !Double.isNaN(lowest[bone]))
                    {
                        best = Math.min(best, ratios[i][bone] * common / lowest[bone]);
                    }
                }

                if (best < Double.MAX_VALUE)
                {
                    reach[i] = best;
                    known[i] = true;
                }
            }

            fill(reach, known, start, end);

            double[] middle = new double[end - start];

            for (int i = start; i < end; i++)
            {
                List<Double> around = new ArrayList<>();

                for (int j = Math.max(start, i - 4); j < Math.min(end, i + 5); j++)
                {
                    around.add(reach[j]);
                }

                middle[i - start] = median(around);
            }

            System.arraycopy(gaussian(middle, 4D), 0, reach, start, middle.length);
        }

        return reach;
    }

    private static double[] nearness(double[] reach, int start, int end)
    {
        List<Double> values = new ArrayList<>();
        double[] near = new double[end - start];

        for (int i = start; i < end; i++)
        {
            if (reach[i] > 0D)
            {
                values.add(reach[i]);
            }
        }

        double typical = values.isEmpty() ? 0D : median(values);

        for (int i = start; i < end; i++)
        {
            near[i - start] = typical > 0D && reach[i] > 0D ? clamp(reach[i] / typical, 0.75D, 1.33D) : 1D;
        }

        return near;
    }

    private static double[] facing(List<DanceFrame> frames, List<Integer> cuts, double[] reach)
    {
        int count = frames.size();
        double[] facing = new double[count];
        boolean[] known = new boolean[count];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            List<Double> shoulders = new ArrayList<>();
            List<Double> hips = new ArrayList<>();
            boolean any = false;

            for (int i = start; i < end; i++)
            {
                DanceFrame frame = frames.get(i);

                if (frame.found && frame.valid[5] && frame.valid[6])
                {
                    shoulders.add(Math.abs(frame.x[5] - frame.x[6]) * reach[i]);
                }

                if (frame.found && frame.valid[11] && frame.valid[12])
                {
                    hips.add(Math.abs(frame.x[11] - frame.x[12]) * reach[i]);
                }
            }

            double wideShoulders = shoulders.size() >= 3 ? percentile(shoulders, 0.9D) : 0.36D;
            double wideHips = hips.size() >= 3 ? percentile(hips, 0.9D) : 0.25D;

            for (int i = start; i < end; i++)
            {
                DanceFrame frame = frames.get(i);
                double best = Double.NaN;

                if (frame.found && frame.valid[5] && frame.valid[6] && wideShoulders > 1.0E-6D)
                {
                    best = clamp((frame.x[5] - frame.x[6]) * reach[i] / wideShoulders, -1D, 1D);
                }

                if (frame.found && frame.valid[11] && frame.valid[12] && wideHips > 1.0E-6D)
                {
                    double hip = clamp((frame.x[11] - frame.x[12]) * reach[i] / wideHips, -1D, 1D);

                    if (Double.isNaN(best) || Math.abs(hip) > Math.abs(best))
                    {
                        best = hip;
                    }
                }

                if (!Double.isNaN(best))
                {
                    facing[i] = best;
                    known[i] = true;
                    any = true;
                }
            }

            if (any)
            {
                fill(facing, known, start, end);
            }
            else
            {
                Arrays.fill(facing, start, end, 1D);
            }
        }

        return facing;
    }

    private static void lift(List<DanceFrame> frames, Vector3d[][] points, List<Integer> cuts, double[] facing, boolean[][] hidden)
    {
        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            List<Double> torsos = new ArrayList<>();

            for (int i = start; i < end; i++)
            {
                DanceFrame frame = frames.get(i);

                if (frame.found && frame.valid[5] && frame.valid[6] && frame.valid[11] && frame.valid[12])
                {
                    Vector3d[] p = points[i];

                    torsos.add(Math.hypot(
                        (p[5].x + p[6].x - p[11].x - p[12].x) / 2D,
                        (p[5].y + p[6].y - p[11].y - p[12].y) / 2D
                    ));
                }
            }

            double torso = torsos.size() >= 3 ? percentile(torsos, 0.9D) : 0D;
            double[] memory = new double[BONES.length + 1];

            for (int i = start; i < end; i++)
            {
                Vector3d[] p = points[i];
                double forward = facing[i] >= 0D ? 1D : -1D;

                if (torso > 0D)
                {
                    Vector3d hips = new Vector3d(p[11]).add(p[12]).mul(0.5D);
                    Vector3d shoulders = new Vector3d(p[5]).add(p[6]).mul(0.5D);
                    double dz = raise(new Vector3d(shoulders).sub(hips), torso, 0.8D, memory, BONES.length, forward, false);
                    double shift = hips.z + dz - shoulders.z;

                    for (int joint = 0; joint <= 10; joint++)
                    {
                        p[joint].z += shift;
                    }
                }

                for (int k = 0; k < BONES.length; k++)
                {
                    int a = BONES[k][0];
                    int b = BONES[k][1];
                    double dz = raise(new Vector3d(p[b]).sub(p[a]), BONES[k][2] / 100D, SLACK, memory, k, forward, hidden != null && hidden[i][b]);
                    double shift = p[a].z + dz - p[b].z;

                    p[b].z += shift;

                    if (b == 7 || b == 8 || b == 13 || b == 14)
                    {
                        p[b + 2].z += shift;
                    }
                }
            }
        }
    }

    private static double raise(Vector3d bone, double length, double slack, double[] memory, int index, double forward, boolean behind)
    {
        double flat = Math.hypot(bone.x, bone.y);
        double needed = Math.sqrt(Math.max(0D, slack * slack * length * length - flat * flat));

        if (behind)
        {
            memory[index] = -1D;

            return bone.z < 0D && -bone.z >= needed ? bone.z : -needed;
        }

        if (Math.abs(bone.z) > 0.03D)
        {
            memory[index] = Math.signum(bone.z);
        }

        if (Math.abs(bone.z) >= needed)
        {
            return bone.z;
        }

        double sign = Math.abs(bone.z) > 0.03D ? Math.signum(bone.z) : memory[index] != 0D ? memory[index] : forward;

        memory[index] = sign;

        return sign * needed;
    }

    private static boolean[][] hidden(List<DanceFrame> frames)
    {
        int count = frames.size();
        boolean[][] inside = new boolean[count][DanceFrame.JOINTS];
        boolean[][] hidden = new boolean[count][DanceFrame.JOINTS];

        for (int i = 0; i < count; i++)
        {
            DanceFrame frame = frames.get(i);

            if (!frame.found || !frame.valid[5] || !frame.valid[6] || !frame.valid[11] || !frame.valid[12])
            {
                continue;
            }

            double minX = Math.min(Math.min(frame.x[5], frame.x[6]), Math.min(frame.x[11], frame.x[12]));
            double maxX = Math.max(Math.max(frame.x[5], frame.x[6]), Math.max(frame.x[11], frame.x[12]));
            double minY = Math.min(frame.y[5], frame.y[6]);
            double maxY = Math.max(frame.y[11], frame.y[12]);
            double margin = (maxX - minX) * 0.15D;
            double torso = Math.hypot((frame.x[5] + frame.x[6] - frame.x[11] - frame.x[12]) / 2D, (frame.y[5] + frame.y[6] - frame.y[11] - frame.y[12]) / 2D);

            for (int joint = 7; joint <= 10; joint++)
            {
                inside[i][joint] = !frame.valid[joint]
                    && frame.x[joint] > minX - margin && frame.x[joint] < maxX + margin
                    && frame.y[joint] > minY && frame.y[joint] < maxY;
            }

            for (int joint = 13; joint <= 16; joint++)
            {
                int other = joint % 2 == 1 ? joint + 1 : joint - 1;
                int hip = other <= 14 ? other - 2 : other - 4;
                int knee = other <= 14 ? other : other - 2;

                if (frame.valid[joint] || !frame.valid[knee])
                {
                    continue;
                }

                double near = Math.min(
                    segment(frame.x[joint], frame.y[joint], frame.x[hip], frame.y[hip], frame.x[knee], frame.y[knee]),
                    frame.valid[knee + 2] ? segment(frame.x[joint], frame.y[joint], frame.x[knee], frame.y[knee], frame.x[knee + 2], frame.y[knee + 2]) : Double.MAX_VALUE
                );

                inside[i][joint] = near < torso * 0.18D;
            }
        }

        for (int i = 0; i < count; i++)
        {
            for (int joint = 7; joint <= 16; joint++)
            {
                if (frames.get(i).valid[joint])
                {
                    continue;
                }

                for (int j = Math.max(0, i - 2); j <= Math.min(count - 1, i + 2); j++)
                {
                    hidden[i][joint] |= inside[j][joint];
                }
            }
        }

        return hidden;
    }

    static double segment(double x, double y, double ax, double ay, double bx, double by)
    {
        double dx = bx - ax;
        double dy = by - ay;
        double length = dx * dx + dy * dy;
        double t = length > 1.0E-9D ? clamp(((x - ax) * dx + (y - ay) * dy) / length, 0D, 1D) : 0D;

        return Math.hypot(x - (ax + dx * t), y - (ay + dy * t));
    }

    private static double[] heights(List<DanceFrame> frames, List<Integer> cuts, double[] reach)
    {
        double[] heights = new double[frames.size()];

        Arrays.fill(heights, Double.NaN);

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            double focal = frames.get(start).height / 2D / Math.tan(FOV / 2D);
            double[] size = new double[end - start];
            List<Double> residues = new ArrayList<>();

            for (int i = start; i < end; i++)
            {
                size[i - start] = focal * reach[i];
            }

            size = gaussian(size, 6D);

            for (int i = start; i < end; i++)
            {
                DanceFrame frame = frames.get(i);

                if (frame.found && reach[i] > 0D && size[i - start] > 0D && (frame.valid[15] || frame.valid[16]))
                {
                    double feet = Math.max(frame.valid[15] ? frame.y[15] : 0D, frame.valid[16] ? frame.y[16] : 0D);

                    residues.add(feet - focal * CAMERA_HEIGHT / size[i - start]);
                }
            }

            if (residues.size() < 10)
            {
                continue;
            }

            double ground = percentile(residues, 0.8D);

            for (int i = start + (shot > 0 ? SETTLE : 0); i < end; i++)
            {
                DanceFrame frame = frames.get(i);

                if (!frame.found || reach[i] <= 0D || size[i - start] <= 0D || !(frame.valid[11] || frame.valid[12]) || !(frame.valid[15] || frame.valid[16]))
                {
                    continue;
                }

                double hip = frame.valid[11] && frame.valid[12] ? (frame.y[11] + frame.y[12]) / 2D : frame.valid[11] ? frame.y[11] : frame.y[12];

                heights[i] = (ground + focal * CAMERA_HEIGHT / size[i - start] - hip) * reach[i];
            }
        }

        return heights;
    }

    private static double[] footAir(List<DanceFrame> frames, List<Integer> cuts, double[] reach)
    {
        double[] air = new double[frames.size()];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            int length = end - start;
            double[] footY = new double[length];
            double[] kneeY = new double[length];
            double[] bodyY = new double[length];
            double[] raw = new double[length];

            Arrays.fill(footY, Double.NaN);
            Arrays.fill(kneeY, Double.NaN);
            Arrays.fill(bodyY, Double.NaN);

            for (int i = 0; i < length; i++)
            {
                DanceFrame frame = frames.get(start + i);
                double r = reach[start + i];

                if (!frame.found || r <= 0D)
                {
                    continue;
                }

                double center = frame.height > 0F ? frame.height * 0.5D : 0D;

                if (validJoint(frame, 15, true) && validJoint(frame, 16, true))
                {
                    footY[i] = (Math.max(frame.y[15], frame.y[16]) - center) * r;
                }

                if (validJoint(frame, 13, true) && validJoint(frame, 14, true))
                {
                    kneeY[i] = (Math.max(frame.y[13], frame.y[14]) - center) * r;
                }

                if (frame.valid[11] || frame.valid[12])
                {
                    double hip = frame.valid[11] && frame.valid[12] ? (frame.y[11] + frame.y[12]) * 0.5D : frame.valid[11] ? frame.y[11] : frame.y[12];

                    if (frame.valid[5] || frame.valid[6])
                    {
                        double shoulder = frame.valid[5] && frame.valid[6] ? (frame.y[5] + frame.y[6]) * 0.5D : frame.valid[5] ? frame.y[5] : frame.y[6];

                        bodyY[i] = (0.5D * (hip + shoulder) - center) * r;
                    }
                    else
                    {
                        bodyY[i] = (hip - center) * r;
                    }
                }
            }

            double[] smoothFoot = despikeSeries(footY);
            double[] smoothKnee = despikeSeries(kneeY);
            double[] smoothBody = despikeSeries(bodyY);

            for (int i = 0; i < length; i++)
            {
                if (!Double.isFinite(smoothBody[i]))
                {
                    continue;
                }

                List<Double> leftFoot = new ArrayList<>();
                List<Double> rightFoot = new ArrayList<>();
                List<Double> leftKnee = new ArrayList<>();
                List<Double> rightKnee = new ArrayList<>();
                List<Double> leftBody = new ArrayList<>();
                List<Double> rightBody = new ArrayList<>();

                for (int j = Math.max(0, i - AIR_WINDOW); j <= i - AIR_GAP; j++)
                {
                    if (Double.isFinite(smoothFoot[j]))
                    {
                        leftFoot.add(smoothFoot[j]);
                    }

                    if (Double.isFinite(smoothKnee[j]))
                    {
                        leftKnee.add(smoothKnee[j]);
                    }

                    if (Double.isFinite(smoothBody[j]))
                    {
                        leftBody.add(smoothBody[j]);
                    }
                }

                for (int j = i + AIR_GAP; j <= Math.min(length - 1, i + AIR_WINDOW); j++)
                {
                    if (Double.isFinite(smoothFoot[j]))
                    {
                        rightFoot.add(smoothFoot[j]);
                    }

                    if (Double.isFinite(smoothKnee[j]))
                    {
                        rightKnee.add(smoothKnee[j]);
                    }

                    if (Double.isFinite(smoothBody[j]))
                    {
                        rightBody.add(smoothBody[j]);
                    }
                }

                if (leftBody.size() < 4 || rightBody.size() < 4)
                {
                    continue;
                }

                double bodyBase = Math.min(percentile(leftBody, 0.5D), percentile(rightBody, 0.5D));
                double bodyLift = bodyBase - smoothBody[i];
                double lift = 0D;

                if (leftFoot.size() >= 4 && rightFoot.size() >= 4)
                {
                    if (Double.isFinite(smoothFoot[i]))
                    {
                        double footBase = Math.min(percentile(leftFoot, 0.7D), percentile(rightFoot, 0.7D));
                        double footLift = footBase - smoothFoot[i];

                        lift = Math.min(footLift, bodyLift * 1.35D) - AIR_FLOOR;
                    }
                }
                else if (leftKnee.size() >= 4 && rightKnee.size() >= 4)
                {
                    if (Double.isFinite(smoothKnee[i]))
                    {
                        double kneeBase = Math.min(percentile(leftKnee, 0.65D), percentile(rightKnee, 0.65D));
                        double kneeLift = kneeBase - smoothKnee[i];

                        lift = Math.min(kneeLift, bodyLift * 1.25D) - 0.055D;
                    }
                }
                else if (leftBody.size() >= 5 && rightBody.size() >= 5)
                {
                    double waistBase = Math.min(percentile(leftBody, 0.35D), percentile(rightBody, 0.35D));

                    lift = waistBase - smoothBody[i] - 0.095D;
                }

                raw[i] = clamp(lift, 0D, JUMP_MAX);
            }

            double[] filtered = gaussian(raw, 1D);

            for (int i = 0; i < length; i++)
            {
                air[start + i] = raw[i] > 0D || filtered[i] >= 0.02D ? filtered[i] : 0D;
            }
        }

        return air;
    }

    private static double[] despikeSeries(double[] values)
    {
        double[] smooth = new double[values.length];

        for (int i = 0; i < values.length; i++)
        {
            if (i > 0 && i < values.length - 1 && Double.isFinite(values[i - 1]) && Double.isFinite(values[i]) && Double.isFinite(values[i + 1]))
            {
                smooth[i] = Math.max(Math.min(values[i - 1], values[i]), Math.min(Math.max(values[i - 1], values[i]), values[i + 1]));
            }
            else
            {
                smooth[i] = values[i];
            }
        }

        return smooth;
    }

    private static double[] depth(List<DanceFrame> frames, List<Integer> cuts, double[] reach, boolean advanced)
    {
        double[] depth = new double[frames.size()];
        double carried = 0D;

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            double focal = focal(frames.get(start), advanced);
            double[] distance = distances(frames, start, end, focal, reach, advanced);

            for (int i = start; i < end; i++)
            {
                depth[i] = reach[start] > 0D ? carried + distance[i - start] - distance[0] : carried;
            }

            carried = depth[end - 1];
        }

        return depth;
    }

    private static double[] distances(List<DanceFrame> frames, int start, int end, double focal, double[] reach, boolean advanced)
    {
        double[] distance = new double[end - start];

        for (int i = start; i < end; i++)
        {
            distance[i - start] = focal * reach[i];
        }

        distance = gaussian(distance, 6D);

        return ground(frames, start, end, focal, distance, advanced);
    }

    private static double[] ground(List<DanceFrame> frames, int start, int end, double focal, double[] distance, boolean advanced)
    {
        int length = end - start;
        double[] feet = new double[length];
        boolean[] known = new boolean[length];
        List<Double> heights = new ArrayList<>();
        List<Double> distances = new ArrayList<>();

        for (int i = 0; i < length; i++)
        {
            DanceFrame frame = frames.get(start + i);
            boolean leftFoot = validJoint(frame, 15, advanced);
            boolean rightFoot = validJoint(frame, 16, advanced);

            if (frame.found && (leftFoot || rightFoot))
            {
                feet[i] = Math.max(leftFoot ? frame.y[15] : 0D, rightFoot ? frame.y[16] : 0D);
                known[i] = true;
                heights.add(feet[i]);
            }

            if (distance[i] > 0D)
            {
                distances.add(distance[i]);
            }
        }

        if (heights.size() < Math.max(5, length / 2) || distances.isEmpty())
        {
            return distance;
        }

        double typical = median(heights);
        double lift = focal * CAMERA_HEIGHT / median(distances);
        double[] result = new double[length];

        fill(feet, known, 0, length);

        for (int i = 0; i < length; i++)
        {
            List<Double> around = new ArrayList<>();

            for (int j = Math.max(0, i - 7); j < Math.min(length, i + 8); j++)
            {
                around.add(feet[j]);
            }

            double away = focal * CAMERA_HEIGHT / Math.max(lift * 0.25D, percentile(around, 0.8D) - typical + lift);

            result[i] = distance[i] > 0D ? clamp(away, distance[i] * 0.6D, distance[i] * 1.6D) : away;
        }

        return gaussian(result, 3D);
    }

    private static double percentile(List<Double> values, double fraction)
    {
        double[] sorted = new double[values.size()];

        for (int i = 0; i < sorted.length; i++)
        {
            sorted[i] = values.get(i);
        }

        Arrays.sort(sorted);

        return sorted[(int) Math.min(sorted.length - 1, Math.floor(fraction * (sorted.length - 1) + 0.5D))];
    }

    private static double angle(double value)
    {
        return value - Math.PI * 2D * Math.floor((value + Math.PI) / (Math.PI * 2D));
    }

    private static boolean hipsSeen(List<DanceFrame> frames, int start, int end)
    {
        int seen = 0;
        int found = 0;

        for (int i = start; i < end; i++)
        {
            DanceFrame frame = frames.get(i);

            found += frame.found ? 1 : 0;
            seen += frame.found && frame.valid[11] && frame.valid[12] ? 1 : 0;
        }

        return found == 0 || seen > found * 0.5D;
    }

    private static double[] weights(List<DanceFrame> frames, int joint, int start, int end)
    {
        int length = end - start;
        boolean[] seen = new boolean[length];
        boolean present = false;

        for (int i = 0; i < length; i++)
        {
            seen[i] = frames.get(start + i).valid[joint];
            present |= frames.get(start + i).found;
        }

        for (int i = 0; i < length; i++)
        {
            int to = i;

            while (to < length && seen[to])
            {
                to++;
            }

            if (to > i && to - i < 3 && length >= 3)
            {
                Arrays.fill(seen, i, to, false);
            }

            i = to;
        }

        int last = -1;

        for (int i = 0; i < length; i++)
        {
            if (seen[i])
            {
                if (last >= 0 && i - last <= 12)
                {
                    Arrays.fill(seen, last + 1, i, true);
                }

                last = i;
            }
        }

        double[] weights = new double[length];

        for (int i = 0; i < length; i++)
        {
            int nearest = Integer.MAX_VALUE;

            for (int j = Math.max(0, i - 8); j < Math.min(length, i + 9); j++)
            {
                if (seen[j])
                {
                    nearest = Math.min(nearest, Math.abs(i - j));
                }
            }

            double weight = present ? Math.max(0D, 1D - nearest / 8D) : 1D;

            weights[i] = weight * weight * (3D - 2D * weight);
        }

        return weights;
    }

    private static Vector3d toward(Vector3d from, Vector3d to, double weight)
    {
        if (weight >= 1D)
        {
            return to;
        }

        Vector3d axis = new Vector3d(from).cross(to);

        if (axis.length() < 1.0E-6D)
        {
            return new Vector3d(weight > 0.5D ? to : from);
        }

        double angle = Math.atan2(axis.length(), from.dot(to)) * Math.max(0D, weight);

        return new Matrix3d().rotation(angle, axis.normalize()).transform(new Vector3d(from));
    }

    private static double[] travel(List<DanceFrame> frames, Vector3d[][] points, List<Integer> cuts)
    {
        double[] travel = new double[points.length];
        double carried = 0D;

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            double[] hips = new double[end - start];

            boolean seen = hipsSeen(frames, start, end);

            for (int i = start; i < end; i++)
            {
                hips[i - start] = seen ? (points[i][11].x + points[i][12].x) / 2D : 0D;
            }

            hips = gaussian(hips, 2D);

            for (int i = start; i < end; i++)
            {
                travel[i] = carried + hips[i - start] - hips[0];
            }

            carried = travel[end - 1];
        }

        return travel;
    }

    private static void pose(List<DanceFrame> frames, Vector3d[][] points, double[] facing, double[] turns, double[] travel, Matrix3d[][] worlds, int start, int end, DanceOcclusion occlusion)
    {
        int length = end - start;
        boolean hipsSeen = hipsSeen(frames, start, end);
        double[] leftElbow = weights(frames, 7, start, end);
        double[] rightElbow = weights(frames, 8, start, end);
        double[] leftWrist = weights(frames, 9, start, end);
        double[] rightWrist = weights(frames, 10, start, end);
        double[] pace = new double[length];
        double walked = 0D;

        for (int i = 1; i < length; i++)
        {
            pace[i] = Math.abs(travel[start + i] - travel[start + i - 1]);
        }

        pace = gaussian(pace, 3D);
        double[] heading = new double[length];
        double[][] head = new double[3][length];
        double[] glance = new double[length];
        double[] backward = new double[length];
        double prevDeep = 0D;

        for (int i = 0; i < length; i++)
        {
            Vector3d[] p = points[start + i];
            Vector3d ears = new Vector3d(p[3]).sub(p[4]);
            Vector3d nose = new Vector3d(p[0]).sub(new Vector3d(p[3]).add(p[4]).mul(0.5D));
            double wide = Math.max(Math.abs(ears.x), 0.08D);
            double front = facing[start + i];
            double across = front * 0.36D;
            double deep = p[5].z - p[6].z;

            if (hipsSeen && Math.abs(front) < TURNED)
            {
                double magnitude = 0.36D * Math.sqrt(Math.max(0D, 1D - front * front));

                if (occlusion != null)
                {
                    double sign = Math.abs(nose.x) > wide * 0.18D ? -Math.signum(nose.x)
                        : Math.abs(deep) > 0.04D ? Math.signum(deep)
                        : prevDeep != 0D ? Math.signum(prevDeep)
                        : -Math.copySign(1D, nose.x);

                    deep = Math.copySign(magnitude, sign);
                }
                else
                {
                    deep = -Math.copySign(magnitude, nose.x);
                }
            }

            if (Math.abs(deep) > 0.03D)
            {
                prevDeep = deep;
            }

            heading[i] = Math.atan2(-deep, across) * (hipsSeen ? 1D : 0.35D);
            glance[i] = Math.atan2(nose.x, wide * 0.6D);
            backward[i] = Math.abs(ears.x) > 0.04D ? -Math.signum(ears.x) : 0D;
            head[1][i] = Math.atan2(-nose.y - wide * 0.25D, wide * 1.2D);
            head[2][i] = Math.atan2(ears.y, wide);
        }

        for (int i = 1; i < length; i++)
        {
            heading[i] -= Math.PI * 2D * Math.round((heading[i] - heading[i - 1]) / (Math.PI * 2D));
        }

        heading = gaussian(heading, 2D);
        double[] relative = new double[length];

        for (int i = 0; i < length; i++)
        {
            double ahead = glance[i];
            double behind = Math.PI - glance[i];
            double costAhead = Math.abs(angle(ahead - heading[i])) + (backward[i] > 0D ? 0.3D : 0D);
            double costBehind = Math.abs(angle(behind - heading[i])) + (backward[i] < 0D ? 0.3D : 0D);
            double chosen = costBehind < costAhead ? behind : ahead;

            relative[i] = clamp(angle(chosen - heading[i]), -NECK, NECK);
        }

        if (occlusion != null)
        {
            relative = gaussian(despikeSeries(relative), 1.5D);

            for (int i = 0; i < length; i++)
            {
                head[0][i] = heading[i] + clamp(relative[i], -NECK, NECK);
            }

            head[1] = gaussian(head[1], 1.5D);
            head[2] = gaussian(head[2], 1.5D);
        }
        else
        {
            for (int i = 0; i < length; i++)
            {
                head[0][i] = heading[i] + relative[i];
            }

            for (int i = 1; i < length; i++)
            {
                head[0][i] -= Math.PI * 2D * Math.round((head[0][i] - head[0][i - 1]) / (Math.PI * 2D));
            }

            for (int i = 0; i < 3; i++)
            {
                head[i] = gaussian(head[i], 1.5D);
            }
        }

        double[] legs = new double[2];

        for (int i = start; i < end; i++)
        {
            legs[0] += validJoint(frames.get(i), 13, occlusion != null) ? 1D : 0D;
            legs[1] += validJoint(frames.get(i), 14, occlusion != null) ? 1D : 0D;
        }

        boolean present = false;

        for (int i = start; i < end; i++)
        {
            present |= frames.get(i).found;
        }

        boolean legsSeen = !present || Math.min(legs[0], legs[1]) / length > 0.5D;
        Vector3d[] memory = new Vector3d[DanceMotion.BONES.length];

        for (int i = start; i < end; i++)
        {
            double turn = turns[i];
            Matrix3d spin = new Matrix3d().rotationY(turn);
            Vector3d[] p = new Vector3d[DanceFrame.JOINTS];

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                p[joint] = spin.transform(new Vector3d(points[i][joint]));
            }

            Vector3d hips = new Vector3d(p[11]).add(p[12]).mul(0.5D);
            Vector3d shoulders = new Vector3d(p[5]).add(p[6]).mul(0.5D);
            double torso = heading[i - start] + turn;
            Vector3d flat = new Vector3d(Math.cos(torso), 0D, -Math.sin(torso));
            Matrix3d anchor = basis(flat, new Vector3d(0D, 1D, 0D));
            Vector3d lean = hipsSeen ? new Vector3d(shoulders).sub(hips) : new Vector3d(0D, 1D, 0D);
            Vector3d side = new Vector3d(flat).mul(0.36D).add(0D, p[5].y - p[6].y, 0D);
            Matrix3d chest = basis(side, lean);
            Vector3d anchorUp = anchor.getColumn(1, new Vector3d());
            Vector3d chestUp = chest.getColumn(1, new Vector3d());
            Matrix3d middle = swing(anchorUp, chestUp.add(anchorUp)).mul(anchor);
            Matrix3d[] world = new Matrix3d[DanceMotion.BONES.length];

            world[ANCHOR] = anchor;
            world[BODY] = middle;
            world[CHEST] = chest;

            double yaw = head[0][i - start] + turn;
            double pitch = clamp(head[1][i - start], -0.6D, 0.6D);
            double roll = clamp(head[2][i - start], -0.6D, 0.6D);

            world[HEAD] = new Matrix3d().rotationY(yaw)
                .mul(new Matrix3d().rotationX(-pitch))
                .mul(new Matrix3d().rotationZ(roll));

            double back = occlusion == null ? 0D : -chest.getColumn(2, new Vector3d()).dot(spin.getColumn(2, new Vector3d()));
            double left = occlusion != null && occlusion.behindTorso(i, 9) ? back : 0D;
            double right = occlusion != null && occlusion.behindTorso(i, 10) ? back : 0D;

            limb(world, chest, p, LEFT_ARM, 5, 7, 9, -1D, ARM_TURN, memory, leftElbow[i - start], leftWrist[i - start], left);
            limb(world, chest, p, RIGHT_ARM, 6, 8, 10, -1D, ARM_TURN, memory, rightElbow[i - start], rightWrist[i - start], right);

            if (legsSeen)
            {
                limb(world, anchor, p, LEFT_LEG, 11, 13, 15, 1D, LEG_TURN, memory, 1D, 1D, 0D);
                limb(world, anchor, p, RIGHT_LEG, 12, 14, 16, 1D, LEG_TURN, memory, 1D, 1D, 0D);
            }
            else
            {
                walked += pace[i - start];

                double phase = walked / 0.5D * Math.PI * 2D;
                double stride = clamp((pace[i - start] - 0.006D) / 0.02D, 0D, 1D);

                for (int leg : new int[] {LEFT_LEG, RIGHT_LEG})
                {
                    double angle = Math.toRadians(22D) * stride * Math.sin(phase + (leg == LEFT_LEG ? 0D : Math.PI));

                    world[leg] = new Matrix3d(anchor).mul(new Matrix3d().rotationX(angle));
                    world[leg + 1] = new Matrix3d(world[leg]);
                }
            }

            worlds[i] = world;
        }
    }

    private static void holdBehind(Matrix3d[] world, int bone, double turn, double weight)
    {
        if (weight <= 0D)
        {
            return;
        }

        Vector3d camera = new Vector3d(0D, 0D, 1D).rotateY(turn);
        Vector3d shoulder = world[CHEST].transform(new Vector3d(bone == LEFT_ARM ? 0.375D : -0.375D, 0.25D, 0D));
        Vector3d hand = world[bone].transform(new Vector3d(0D, -0.25D, 0D))
            .add(world[bone + 1].transform(new Vector3d(0D, -0.3D, 0D)));
        double length = hand.length();
        double z = hand.dot(camera);
        double target = Math.max(-length * 0.98D, -0.14D - shoulder.dot(camera));

        if (z <= target || length < 1.0E-6D)
        {
            return;
        }

        Vector3d axis = new Vector3d(hand).cross(camera).negate();

        if (axis.lengthSquared() < 1.0E-10D)
        {
            axis.set(1D, 0D, 0D).rotateY(turn);
        }

        double angle = Math.asin(clamp(z / length, -1D, 1D)) - Math.asin(target / length);
        Matrix3d correction = new Matrix3d().rotation(angle * weight, axis.normalize());

        world[bone] = new Matrix3d(correction).mul(world[bone]);
        world[bone + 1] = correction.mul(world[bone + 1]);
    }

    static void constrain(Matrix3d[] world, int bone, double hinge, double degrees)
    {
        Matrix3d relative = new Matrix3d(world[bone]).transpose().mul(world[bone + 1]);
        double angle = Math.atan2(relative.m12, relative.m11) * hinge;

        world[bone + 1] = new Matrix3d(world[bone]).rotateX(hinge * clamp(angle, 0D, Math.toRadians(degrees)));
    }

    private static void limb(Matrix3d[] world, Matrix3d parent, Vector3d[] p, int bone, int a, int b, int c, double hinge, double limit, Vector3d[] memory, double joint, double end, double depthSide)
    {
        Vector3d down = parent.transform(new Vector3d(0D, -1D, 0D));
        Vector3d upper = toward(down, unit(new Vector3d(p[b]).sub(p[a]), down), joint);
        Vector3d lower = toward(upper, unit(new Vector3d(p[c]).sub(p[b]), upper), Math.min(joint, end));
        if (bone == LEFT_ARM || bone == RIGHT_ARM)
        {
            lower = outsideBody(parent, upper, lower, bone == LEFT_ARM ? 1D : -1D, depthSide);
        }

        Vector3d natural = swing(down, upper).mul(parent).getColumn(0, new Vector3d());
        double raised = unit(down, new Vector3d(0D, -1D, 0D)).dot(upper);

        if (raised < -0.6D && memory[bone] != null)
        {
            double trust = clamp((raised + 1D) / 0.4D, 0D, 1D);
            Vector3d carried = new Vector3d(memory[bone]).sub(new Vector3d(upper).mul(memory[bone].dot(upper)));

            if (carried.length() > 1.0E-6D)
            {
                Vector3d mixed = carried.normalize().mul(1D - trust).add(new Vector3d(natural).mul(trust));

                if (mixed.length() > 1.0E-6D)
                {
                    natural = mixed.normalize();
                }
            }
        }

        memory[bone] = new Vector3d(natural);

        Vector3d axis = new Vector3d(upper).cross(lower);
        double bend = Math.atan2(axis.length(), upper.dot(lower));
        double weight = clamp((bend - Math.toRadians(12D)) / Math.toRadians(25D), 0D, 1D);
        Vector3d up = new Vector3d(upper).negate();
        double twist = 0D;

        if (weight > 0D)
        {
            Vector3d wanted = unit(axis, natural).mul(hinge);
            double needed = Math.atan2(new Vector3d(natural).cross(wanted).dot(up), natural.dot(wanted));

            if (Math.abs(needed) > limit)
            {
                needed = Math.copySign(limit * (Math.PI - Math.abs(needed)) / (Math.PI - limit), needed);

                Vector3d held = new Vector3d(natural).mul(Math.cos(needed)).add(new Vector3d(up).cross(natural).mul(Math.sin(needed)));
                Vector3d aimed = new Vector3d(upper).mul(Math.cos(bend)).add(held.mul(hinge).cross(upper).mul(Math.sin(bend)));

                lower = unit(new Vector3d(lower).mul(1D - weight).add(aimed.mul(weight)), upper);
            }

            twist = needed * weight;
        }

        Vector3d side = new Vector3d(natural).mul(Math.cos(twist)).add(new Vector3d(up).cross(natural).mul(Math.sin(twist)));
        Matrix3d first = basis(side, up);

        world[bone] = first;
        world[bone + 1] = swing(upper, lower).mul(first);
    }

    private static Vector3d outsideBody(Matrix3d chest, Vector3d upper, Vector3d lower, double side, double depthSide)
    {
        Matrix3d inverse = new Matrix3d(chest).transpose();
        Vector3d elbow = inverse.transform(new Vector3d(upper)).mul(0.25D).add(0.375D * side, 0.25D, 0D);
        Vector3d hand = inverse.transform(new Vector3d(lower)).mul(0.3D).add(elbow);

        if (Math.abs(hand.x) >= 0.3D || Math.abs(hand.z) >= 0.2D || hand.y < -0.4D || hand.y > 0.4D)
        {
            return lower;
        }

        hand.z = Math.abs(depthSide) > 0.3D ? Math.copySign(0.22D, depthSide) : (hand.z + elbow.z < 0D ? -0.22D : 0.22D);

        return unit(chest.transform(hand.sub(elbow)), lower);
    }

    private static void smooth(Matrix3d[][] worlds, Matrix3d[][] smoothed, int start, int end)
    {
        int length = end - start;
        int bones = DanceMotion.BONES.length;
        double[][][] middle = new double[length][bones][];

        for (int i = 0; i < length; i++)
        {
            for (int bone = 0; bone < bones; bone++)
            {
                double[] value = worlds[start + i][bone].get(new double[9]);

                if (i > 0 && i < length - 1)
                {
                    double[] before = worlds[start + i - 1][bone].get(new double[9]);
                    double[] after = worlds[start + i + 1][bone].get(new double[9]);

                    for (int v = 0; v < 9; v++)
                    {
                        value[v] = Math.max(Math.min(before[v], value[v]), Math.min(Math.max(before[v], value[v]), after[v]));
                    }
                }

                middle[i][bone] = value;
            }
        }

        for (int i = 0; i < length; i++)
        {
            smoothed[start + i] = new Matrix3d[bones];

            int from = Math.max(0, i - 6);
            int to = Math.min(length, i + 7);

            for (int bone = 0; bone < bones; bone++)
            {
                double[] sum = new double[9];
                double total = 0D;

                for (int j = from; j < to; j++)
                {
                    double weight = Math.exp(-0.5D * Math.pow((j - i) / 1.3D, 2D));

                    for (int v = 0; v < 9; v++)
                    {
                        sum[v] += middle[j][bone][v] * weight;
                    }

                    total += weight;
                }

                for (int v = 0; v < 9; v++)
                {
                    sum[v] /= total;
                }

                smoothed[start + i][bone] = orthonormal(new Matrix3d().set(sum), worlds[start + i][bone]);
            }
        }
    }

    private static Matrix3d orthonormal(Matrix3d matrix, Matrix3d fallback)
    {
        Matrix3d current = new Matrix3d(matrix);

        for (int i = 0; i < 20; i++)
        {
            if (current.determinant() < 1.0E-4D)
            {
                return new Matrix3d(fallback);
            }

            Matrix3d inverse = new Matrix3d(current).invert().transpose();

            current.add(inverse).scale(0.5D);
        }

        return current;
    }

    private static DanceMotion local(Matrix3d[][] worlds, Matrix3d[] rest, List<Integer> cuts, double[] turns, double[] travel, double[] depth, double[] heights, boolean walk, boolean advanced)
    {
        int count = worlds.length;
        DanceMotion motion = new DanceMotion(count);
        Vector3d[] previous = new Vector3d[DanceMotion.BONES.length];
        double[] lows = new double[count];
        Vector3d[][] feet = new Vector3d[count][2];

        for (int bone = 0; bone < previous.length; bone++)
        {
            previous[bone] = new Vector3d();
        }

        for (int i = 0; i < count; i++)
        {
            Matrix3d[] world = worlds[i];
            double lowest = Double.MAX_VALUE;

            for (int side = 0; side < 2; side++)
            {
                int leg = side == 0 ? LEFT_LEG : RIGHT_LEG;
                Vector3d hip = world[BODY].transform(new Vector3d(leg == LEFT_LEG ? 0.125D : -0.125D, 0D, 0D));
                Vector3d knee = world[leg].transform(new Vector3d(0D, -0.375D, 0D)).add(hip);
                Vector3d foot = world[leg + 1].transform(new Vector3d(0D, -0.375D, 0D)).add(knee);

                feet[i][side] = new Vector3d(foot);
                lowest = Math.min(lowest, foot.y + 0.75D);
            }

            lows[i] = lowest;

            for (int bone = 0; bone < DanceMotion.BONES.length; bone++)
            {
                Matrix3d parent = PARENTS[bone] < 0 ? new Matrix3d() : world[PARENTS[bone]];
                Matrix3d local = new Matrix3d(rest[bone]).transpose()
                    .mul(new Matrix3d(parent).transpose())
                    .mul(world[bone])
                    .mul(rest[bone]);

                previous[bone] = euler(local, previous[bone]);
                motion.rotations[i][bone] = new Vector3f((float) previous[bone].x, (float) previous[bone].y, (float) previous[bone].z);
            }
        }

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            int start = cuts.get(shot);
            int end = cuts.get(shot + 1);
            double[] floor;
            double[] air;

            if (advanced)
            {
                floor = gaussian(despikeSeries(Arrays.copyOfRange(lows, start, end)), 0.5D);
                air = heights != null ? Arrays.copyOfRange(heights, start, end) : new double[floor.length];
            }
            else
            {
                floor = gaussian(Arrays.copyOfRange(lows, start, end), 2D);
                air = new double[floor.length];
                double[] raw = new double[air.length];

                for (int i = 0; heights != null && i < air.length; i++)
                {
                    raw[i] = Double.isNaN(heights[start + i]) ? Double.NaN : heights[start + i] - (0.75D - floor[i]);
                }

                for (int i = 0; heights != null && i < air.length; i++)
                {
                    List<Double> around = new ArrayList<>();

                    for (int j = Math.max(0, i - JUMP_WINDOW); j <= Math.min(air.length - 1, i + JUMP_WINDOW); j++)
                    {
                        if (!Double.isNaN(raw[j]))
                        {
                            around.add(raw[j]);
                        }
                    }

                    air[i] = Double.isNaN(raw[i]) || around.size() < 5 ? 0D : clamp(raw[i] - percentile(around, 0.2D) - JUMP_FLOOR, 0D, JUMP_MAX);
                }

                air = gaussian(air, 1.5D);
            }

            Vector3d[] movedList = new Vector3d[floor.length];

            for (int i = 0; i < floor.length; i++)
            {
                movedList[i] = new Matrix3d().rotationY(turns[start + i]).transform(new Vector3d(travel[start + i], 0D, -depth[start + i])).add(0D, air[i] - floor[i], 0D);
            }

            if (advanced && walk && floor.length > 1)
            {
                double pinX = 0D;
                double pinZ = 0D;
                double prevBaseX = movedList[0].x;
                double prevBaseZ = movedList[0].z;

                for (int i = 1; i < floor.length; i++)
                {
                    int curr = start + i;
                    int prev = curr - 1;
                    double baseX = movedList[i].x;
                    double baseZ = movedList[i].z;
                    double bestMove = Double.MAX_VALUE;
                    double chosenDx = 0D;
                    double chosenDz = 0D;

                    if (air[i - 1] <= 0.015D && air[i] <= 0.015D)
                    {
                        for (int side = 0; side < 2; side++)
                        {
                            double prevH = feet[prev][side].y + 0.75D - lows[prev];
                            double currH = feet[curr][side].y + 0.75D - lows[curr];

                            if (prevH <= 0.035D && currH <= 0.035D)
                            {
                                double dx = (baseX + feet[curr][side].x) - (prevBaseX + feet[prev][side].x);
                                double dz = (baseZ + feet[curr][side].z) - (prevBaseZ + feet[prev][side].z);
                                double move = Math.hypot(dx, dz);

                                if (move < bestMove)
                                {
                                    bestMove = move;
                                    chosenDx = dx;
                                    chosenDz = dz;
                                }
                            }
                        }
                    }

                    if (bestMove <= 0.16D)
                    {
                        pinX = clamp(pinX * 0.96D - chosenDx, -0.24D, 0.24D);
                        pinZ = clamp(pinZ * 0.96D - chosenDz, -0.24D, 0.24D);
                    }
                    else
                    {
                        pinX *= 0.82D;
                        pinZ *= 0.82D;
                    }

                    movedList[i].add(pinX, 0D, pinZ);
                    prevBaseX = baseX;
                    prevBaseZ = baseZ;
                }
            }

            for (int i = 0; i < floor.length; i++)
            {
                Vector3d moved = movedList[i];
                Vector3d offset = new Matrix3d(rest[ANCHOR]).transpose().transform(advanced ? new Vector3d(moved) : moved);

                motion.anchor[start + i] = new Vector3f((float) offset.x, (float) offset.y, (float) offset.z);
                midline(worlds[start + i], moved, motion.points[start + i]);
            }
        }

        return motion;
    }

    private static void midline(Matrix3d[] world, Vector3d moved, Vector3d[] points)
    {
        Vector3d hips = new Vector3d(0D, 0.75D, 0D).add(moved);
        Vector3d chest = world[BODY].transform(new Vector3d(0D, 0.375D, 0D)).add(hips);
        Vector3d neck = world[CHEST].transform(new Vector3d(0D, 0.375D, 0D)).add(chest);
        Vector3d knees = new Vector3d();
        Vector3d ankles = new Vector3d();

        for (int leg : new int[] {LEFT_LEG, RIGHT_LEG})
        {
            Vector3d knee = world[leg].transform(new Vector3d(0D, -0.375D, 0D))
                .add(world[BODY].transform(new Vector3d(leg == LEFT_LEG ? 0.125D : -0.125D, 0D, 0D)))
                .add(hips);
            Vector3d ankle = world[leg + 1].transform(new Vector3d(0D, -0.375D, 0D)).add(knee);

            knees.add(knee.mul(0.5D));
            ankles.add(ankle.mul(0.5D));
        }

        points[0] = world[HEAD].transform(new Vector3d(0D, 0.25D, 0D)).add(neck);
        points[1] = world[CHEST].transform(new Vector3d(0D, 0.25D, 0D)).add(chest);
        points[2] = hips;
        points[3] = knees;
        points[4] = ankles;
    }

    static Vector3d euler(Matrix3d matrix, Vector3d previous)
    {
        double y = Math.asin(clamp(-matrix.m02, -1D, 1D));
        double x = Math.atan2(matrix.m12, matrix.m22);
        double z = Math.atan2(matrix.m01, matrix.m00);
        Vector3d first = wrap(new Vector3d(x, y, z), previous);
        Vector3d second = wrap(new Vector3d(x + Math.PI, Math.PI - y, z + Math.PI), previous);

        return first.distanceSquared(previous) <= second.distanceSquared(previous) ? first : second;
    }

    private static Vector3d wrap(Vector3d angles, Vector3d previous)
    {
        double turn = Math.PI * 2D;

        angles.x -= turn * Math.rint((angles.x - previous.x) / turn);
        angles.y -= turn * Math.rint((angles.y - previous.y) / turn);
        angles.z -= turn * Math.rint((angles.z - previous.z) / turn);

        return angles;
    }

    private static Matrix3d basis(Vector3d side, Vector3d up)
    {
        Vector3d vertical = unit(up, new Vector3d(0D, 1D, 0D));
        Vector3d flat = new Vector3d(side).sub(new Vector3d(vertical).mul(side.dot(vertical)));
        Vector3d horizontal = unit(flat, new Vector3d(vertical.y, vertical.z, vertical.x).cross(vertical).normalize());
        Vector3d front = new Vector3d(horizontal).cross(vertical);

        return new Matrix3d().setColumn(0, horizontal).setColumn(1, vertical).setColumn(2, front);
    }

    private static Matrix3d swing(Vector3d from, Vector3d to)
    {
        Vector3d a = unit(from, new Vector3d(0D, 1D, 0D));
        Vector3d b = unit(to, a);
        Vector3d v = new Vector3d(a).cross(b);
        double c = a.dot(b);

        if (c < -0.999D)
        {
            return new Matrix3d().scaling(1D, -1D, -1D);
        }

        Matrix3d k = new Matrix3d(0D, v.z, -v.y, -v.z, 0D, v.x, v.y, -v.x, 0D);
        Matrix3d square = new Matrix3d(k).mul(k).scale(1D / (1D + c));

        return new Matrix3d().add(k).add(square);
    }

    private static Vector3d unit(Vector3d vector, Vector3d fallback)
    {
        double length = vector.length();

        return length > 1.0E-6D ? new Vector3d(vector).div(length) : new Vector3d(fallback);
    }

    private static double[] gaussian(double[] values, double sigma)
    {
        int radius = (int) Math.ceil(sigma * 4D);
        double[] result = new double[values.length];

        for (int i = 0; i < values.length; i++)
        {
            double sum = 0D;
            double total = 0D;

            for (int j = Math.max(0, i - radius); j < Math.min(values.length, i + radius + 1); j++)
            {
                double weight = Math.exp(-0.5D * Math.pow((j - i) / sigma, 2D));

                sum += values[j] * weight;
                total += weight;
            }

            result[i] = sum / total;
        }

        return result;
    }

    private static void fill(double[] values, boolean[] known, int start, int end)
    {
        int last = -1;

        for (int i = start; i < end; i++)
        {
            if (!known[i])
            {
                continue;
            }

            for (int j = last < 0 ? start : last + 1; j < i; j++)
            {
                values[j] = last < 0 ? values[i] : values[last] + (values[i] - values[last]) * (j - last) / (double) (i - last);
            }

            last = i;
        }

        for (int j = last + 1; last >= 0 && j < end; j++)
        {
            values[j] = values[last];
        }
    }

    private static double median(List<Double> values)
    {
        double[] sorted = new double[values.size()];

        for (int i = 0; i < sorted.length; i++)
        {
            sorted[i] = values.get(i);
        }

        Arrays.sort(sorted);

        int half = sorted.length / 2;

        return sorted.length % 2 == 1 ? sorted[half] : (sorted[half - 1] + sorted[half]) / 2D;
    }

    private static double clamp(double value, double min, double max)
    {
        return Math.max(min, Math.min(max, value));
    }
}
