package mchorse.bbs_mod.videodance;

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

    private static final int[] PARENTS = {-1, ANCHOR, BODY, CHEST, CHEST, LEFT_ARM, CHEST, RIGHT_ARM, BODY, LEFT_LEG, BODY, RIGHT_LEG};

    private static final double[][] LENGTHS = {
        {5, 6, 0.36}, {5, 7, 0.29}, {6, 8, 0.29}, {7, 9, 0.26}, {8, 10, 0.26},
        {11, 13, 0.42}, {12, 14, 0.42}, {13, 15, 0.40}, {14, 16, 0.40}
    };

    public static DanceMotion retarget(List<DanceFrame> frames, Matrix3d[] rest, double[] turns, boolean walk)
    {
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

        double[] scales = scales(frames);

        if (scales == null)
        {
            return null;
        }

        Vector3d[][] points = points(frames, cuts, scales);
        Matrix3d[][] worlds = new Matrix3d[count][];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            pose(frames, points, turns, travel(frames, points, cuts), worlds, cuts.get(shot), cuts.get(shot + 1));
        }

        Matrix3d[][] smoothed = new Matrix3d[count][];

        for (int shot = 0; shot < cuts.size() - 1; shot++)
        {
            smooth(worlds, smoothed, cuts.get(shot), cuts.get(shot + 1));
        }

        double[] travel = walk ? travel(frames, points, cuts) : new double[count];

        DanceMotion motion = local(smoothed, rest, cuts, turns, travel);

        for (int shot = 1; shot < cuts.size() - 1; shot++)
        {
            motion.cut[cuts.get(shot)] = true;
        }

        return motion;
    }

    private static double[] scales(List<DanceFrame> frames)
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

                if (frame.valid[a] && frame.valid[b] && flat > 8D && rest > 0D)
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

    private static Vector3d[][] points(List<DanceFrame> frames, List<Integer> cuts, double[] scales)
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

            for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
            {
                double[][] axes = new double[3][count];
                boolean[] good = new boolean[count];
                boolean any = false;

                for (int i = start; i < end; i++)
                {
                    DanceFrame source = sources[i];

                    axes[0][i] = source.x[joint] * scale;
                    axes[1][i] = -source.y[joint] * scale;
                    axes[2][i] = -source.z[joint];
                    good[i] = frames.get(i).valid[joint];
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
        }

        return points;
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

    private static void pose(List<DanceFrame> frames, Vector3d[][] points, double[] turns, double[] travel, Matrix3d[][] worlds, int start, int end)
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

        for (int i = 0; i < length; i++)
        {
            Vector3d[] p = points[start + i];
            Vector3d ears = new Vector3d(p[3]).sub(p[4]);
            Vector3d nose = new Vector3d(p[0]).sub(new Vector3d(p[3]).add(p[4]).mul(0.5D));
            double wide = Math.max(Math.abs(ears.x), 0.08D);
            double across = p[5].x - p[6].x;
            double deep = p[5].z - p[6].z;

            if (hipsSeen && Math.abs(across) < 0.36D * 0.85D)
            {
                deep = -Math.copySign(Math.sqrt(Math.max(0D, 0.36D * 0.36D - across * across)), nose.x);
            }

            heading[i] = Math.atan2(-deep, across) * (hipsSeen ? 1D : 0.35D);
            head[0][i] = Math.atan2(nose.x, wide * 0.6D);
            head[1][i] = Math.atan2(-nose.y - wide * 0.25D, wide * 1.2D);
            head[2][i] = Math.atan2(ears.y, wide);
        }

        for (int i = 1; i < length; i++)
        {
            heading[i] -= Math.PI * 2D * Math.round((heading[i] - heading[i - 1]) / (Math.PI * 2D));
        }

        heading = gaussian(heading, 2D);

        for (int i = 0; i < 3; i++)
        {
            head[i] = gaussian(head[i], 1.5D);
        }

        double[] legs = new double[2];

        for (int i = start; i < end; i++)
        {
            legs[0] += frames.get(i).valid[13] ? 1D : 0D;
            legs[1] += frames.get(i).valid[14] ? 1D : 0D;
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

            limb(world, chest, p, LEFT_ARM, 5, 7, 9, -1D, ARM_TURN, memory, leftElbow[i - start], leftWrist[i - start]);
            limb(world, chest, p, RIGHT_ARM, 6, 8, 10, -1D, ARM_TURN, memory, rightElbow[i - start], rightWrist[i - start]);

            if (legsSeen)
            {
                limb(world, anchor, p, LEFT_LEG, 11, 13, 15, 1D, LEG_TURN, memory, 1D, 1D);
                limb(world, anchor, p, RIGHT_LEG, 12, 14, 16, 1D, LEG_TURN, memory, 1D, 1D);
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

    private static void limb(Matrix3d[] world, Matrix3d parent, Vector3d[] p, int bone, int a, int b, int c, double hinge, double limit, Vector3d[] memory, double joint, double end)
    {
        Vector3d down = parent.transform(new Vector3d(0D, -1D, 0D));
        Vector3d upper = toward(down, unit(new Vector3d(p[b]).sub(p[a]), down), joint);
        Vector3d lower = toward(upper, unit(new Vector3d(p[c]).sub(p[b]), upper), Math.min(joint, end));
        if (bone == LEFT_ARM || bone == RIGHT_ARM)
        {
            lower = outsideBody(parent, upper, lower, bone == LEFT_ARM ? 1D : -1D);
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

    private static Vector3d outsideBody(Matrix3d chest, Vector3d upper, Vector3d lower, double side)
    {
        Matrix3d inverse = new Matrix3d(chest).transpose();
        Vector3d elbow = inverse.transform(new Vector3d(upper)).mul(0.25D).add(0.375D * side, 0.25D, 0D);
        Vector3d hand = inverse.transform(new Vector3d(lower)).mul(0.3D).add(elbow);

        if (Math.abs(hand.x) >= 0.3D || Math.abs(hand.z) >= 0.2D || hand.y < -0.4D || hand.y > 0.4D)
        {
            return lower;
        }

        hand.z = hand.z + elbow.z < 0D ? -0.22D : 0.22D;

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

    private static DanceMotion local(Matrix3d[][] worlds, Matrix3d[] rest, List<Integer> cuts, double[] turns, double[] travel)
    {
        int count = worlds.length;
        DanceMotion motion = new DanceMotion(count);
        Vector3d[] previous = new Vector3d[DanceMotion.BONES.length];
        double[] lows = new double[count];

        for (int bone = 0; bone < previous.length; bone++)
        {
            previous[bone] = new Vector3d();
        }

        for (int i = 0; i < count; i++)
        {
            Matrix3d[] world = worlds[i];
            double lowest = Double.MAX_VALUE;

            for (int leg : new int[] {LEFT_LEG, RIGHT_LEG})
            {
                Vector3d hip = world[BODY].transform(new Vector3d(leg == LEFT_LEG ? 0.125D : -0.125D, 0D, 0D));
                Vector3d knee = world[leg].transform(new Vector3d(0D, -0.375D, 0D)).add(hip);
                Vector3d foot = world[leg + 1].transform(new Vector3d(0D, -0.375D, 0D)).add(knee);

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
            double[] smooth = gaussian(Arrays.copyOfRange(lows, start, cuts.get(shot + 1)), 2D);

            for (int i = 0; i < smooth.length; i++)
            {
                Vector3d moved = new Matrix3d().rotationY(turns[start + i]).transform(new Vector3d(travel[start + i], 0D, 0D)).add(0D, -smooth[i], 0D);
                Vector3d offset = new Matrix3d(rest[ANCHOR]).transpose().transform(moved);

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

    private static Vector3d euler(Matrix3d matrix, Vector3d previous)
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
