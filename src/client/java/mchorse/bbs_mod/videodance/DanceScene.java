package mchorse.bbs_mod.videodance;

import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

final class DanceScene
{
    private static final double FOCAL = 0.5D / Math.tan(Math.toRadians(DanceCameraSolver.FOV / 2D));
    private static final double CAMERA_HEIGHT = 1.3D;
    private static final int RADIUS = 4;

    static final class Track
    {
        final DanceMotion motion;
        final List<DanceFrame> frames;
        final double[] turns;
        final double[] side;
        final double[] away;

        Track(DanceMotion motion, List<DanceFrame> frames, double[] turns)
        {
            this.motion = motion;
            this.frames = frames;
            this.turns = turns;
            this.side = new double[motion.length()];
            this.away = new double[motion.length()];
        }

        void apply(Matrix3d rest, Vector3d toCentre, double scaleX, double scaleZ, double yaw, double limit)
        {
            Matrix3d inverse = new Matrix3d(rest).transpose();

            for (int i = 0; i < this.side.length; i++)
            {
                Vector3d move = new Vector3d(this.side[i], 0D, -this.away[i]).rotateY(this.turns[i]);
                Vector3d base = new Vector3d(toCentre).rotateY(yaw + this.turns[i]);

                if (Math.abs(scaleX) > 0.001D && Math.abs(scaleZ) > 0.001D)
                {
                    double bound = limit * 4D;

                    move.add(base.x / scaleX, 0D, base.z / scaleZ).rotateY(-this.turns[i]);
                    move.set(clamp(move.x, bound), 0D, clamp(move.z, bound)).rotateY(this.turns[i]);
                }

                for (Vector3d point : this.motion.points[i])
                {
                    point.add(move);
                }

                inverse.transform(move);
                this.motion.anchor[i].add((float) move.x, (float) move.y, (float) move.z);
            }
        }
    }

    static boolean solve(List<Track> tracks, double limit)
    {
        int count = tracks.size();

        if (count < 2)
        {
            return false;
        }

        int length = tracks.get(0).motion.length();
        double centre = 0D;
        double distance = 0D;

        for (Track track : tracks)
        {
            DanceMotion motion = track.motion;

            if (!Double.isFinite(motion.originX) || !(motion.originDistance > 0D)
                || !Double.isFinite(motion.originDistance) || motion.length() != length)
            {
                return false;
            }

            centre += motion.originX / count;
            distance += motion.originDistance / count;
        }

        double[] x = new double[count];
        double[] z = new double[count];
        double[] projected = new double[count];
        double[] feet = new double[count];
        boolean[] cuts = new boolean[length];
        boolean[][] observed = new boolean[count][length];
        List<Integer> split = new ArrayList<>();

        for (int t = 0; t < length; t++)
        {
            double horizon = 0D;
            int grounded = 0;

            for (int i = 0; i < count; i++)
            {
                Track track = tracks.get(i);
                DanceFrame frame = track.frames.get(t);
                Vector3d hips = new Vector3d(track.motion.points[t][2]).rotateY(-track.turns[t]);

                cuts[t] |= frame.cut;
                x[i] = track.motion.originX + hips.x;
                z[i] = track.motion.originDistance - hips.z;
                projected[i] = horizontal(frame);
                feet[i] = Double.NaN;

                boolean leftFoot = DanceRetargeter.validJoint(frame, 15, true);
                boolean rightFoot = DanceRetargeter.validJoint(frame, 16, true);

                if (Double.isFinite(projected[i]) && (leftFoot || rightFoot)
                    && z[i] > 0.5D && hips.y < 0.9D)
                {
                    double low = Math.max(leftFoot ? frame.y[15] : -1D, rightFoot ? frame.y[16] : -1D);

                    feet[i] = low / shortEdge(frame);
                    horizon += feet[i] - FOCAL * CAMERA_HEIGHT / z[i];
                    grounded++;
                }
            }

            if (t == 0 || cuts[t])
            {
                split.add(t);
            }

            if (grounded >= 2)
            {
                horizon /= grounded;
            }

            double[] depths = new double[count];
            double[] targetX = new double[count];
            boolean[] active = new boolean[count];
            int visible = 0;

            for (int i = 0; i < count; i++)
            {
                if (!Double.isFinite(projected[i]) || z[i] <= 0.5D)
                {
                    continue;
                }

                double depth = z[i];

                if (grounded >= 2 && Double.isFinite(feet[i]) && feet[i] > horizon + 0.02D)
                {
                    double estimate = Math.max(0.6D, Math.min(25D, FOCAL * CAMERA_HEIGHT / (feet[i] - horizon)));

                    depth += 0.8D * clamp(estimate - depth, depth * 0.5D);
                }

                double adjustment = order(tracks, t, i, z);

                depth += adjustment * (grounded >= 2 && Double.isFinite(feet[i]) ? 0.35D : 1D);
                depths[i] = Math.max(0.5D, depth);
                targetX[i] = projected[i] * depths[i];
                active[i] = true;
                visible++;
            }

            if (visible < 2)
            {
                continue;
            }

            preserveOrder(projected, depths, targetX, active, visible);

            double meanTargetX = 0D;
            double meanX = 0D;
            double meanDepth = 0D;
            double meanZ = 0D;

            for (int i = 0; i < count; i++)
            {
                if (active[i])
                {
                    meanTargetX += targetX[i] / visible;
                    meanX += x[i] / visible;
                    meanDepth += depths[i] / visible;
                    meanZ += z[i] / visible;
                }
            }

            for (int i = 0; i < count; i++)
            {
                if (active[i])
                {
                    double relX = clamp(targetX[i] - meanTargetX, limit);
                    double relZ = clamp(depths[i] - meanDepth, limit);

                    tracks.get(i).side[t] = relX - (x[i] - meanX);
                    tracks.get(i).away[t] = relZ - (z[i] - meanZ);
                    observed[i][t] = true;
                }
            }
        }

        split.add(length);

        for (int i = 0; i < count; i++)
        {
            Track track = tracks.get(i);

            fillGaps(track.side, observed[i], split);
            fillGaps(track.away, observed[i], split);
            finish(track.side, cuts, track.motion.originX - centre, limit * 4D);
            finish(track.away, cuts, track.motion.originDistance - distance, limit * 4D);
        }

        return true;
    }

    private static void preserveOrder(double[] projected, double[] depths, double[] targetX, boolean[] active, int visible)
    {
        int[] order = new int[visible];
        int filled = 0;

        for (int i = 0; i < active.length; i++)
        {
            if (active[i])
            {
                order[filled++] = i;
            }
        }

        for (int i = 1; i < visible; i++)
        {
            int key = order[i];
            int j = i - 1;

            while (j >= 0 && projected[order[j]] > projected[key])
            {
                order[j + 1] = order[j];
                j--;
            }

            order[j + 1] = key;
        }

        for (int pass = 0; pass < visible; pass++)
        {
            boolean swapped = false;

            for (int k = 0; k < visible - 1; k++)
            {
                int a = order[k];
                int b = order[k + 1];

                if (projected[a] < projected[b] - 0.005D && targetX[a] > targetX[b])
                {
                    double shared = (depths[a] + depths[b]) * 0.5D;

                    targetX[a] = projected[a] * shared;
                    targetX[b] = projected[b] * shared;
                    swapped = true;
                }
            }

            if (!swapped)
            {
                break;
            }
        }
    }

    private static void fillGaps(double[] values, boolean[] observed, List<Integer> split)
    {
        for (int shot = 0; shot < split.size() - 1; shot++)
        {
            int start = split.get(shot);
            int end = split.get(shot + 1);
            int last = -1;

            for (int i = start; i < end; i++)
            {
                if (!observed[i])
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
    }

    private static double order(List<Track> tracks, int frame, int index, double[] z)
    {
        DanceMasks.Sample sample = tracks.get(index).frames.get(frame).surface;

        if (sample == null)
        {
            return 0D;
        }

        double sum = 0D;
        int count = 0;

        for (int j = 0; j < tracks.size(); j++)
        {
            DanceMasks.Sample other = tracks.get(j).frames.get(frame).surface;

            if (j == index || other == null || z[j] <= 0.5D || Math.abs(other.torso - sample.torso) <= other.noise + sample.noise)
            {
                continue;
            }

            double sign = Math.signum(other.torso - sample.torso);
            double gap = sign * (z[index] - z[j]);

            sum += sign * Math.max(0D, Math.min(0.35D, (0.32D - gap) * 0.5D));
            count++;
        }

        return count == 0 ? 0D : sum / count;
    }

    private static double shortEdge(DanceFrame frame)
    {
        return Math.min(frame.width, frame.height);
    }

    private static double horizontal(DanceFrame frame)
    {
        if (!frame.found || frame.height <= 0F || frame.width <= 0F)
        {
            return Double.NaN;
        }

        int joint = frame.valid[11] && frame.valid[12] ? 11 : 5;

        if (!frame.valid[joint] || !frame.valid[joint + 1])
        {
            return Double.NaN;
        }

        return (frame.x[joint] + frame.x[joint + 1] - frame.width) / (2D * shortEdge(frame) * FOCAL);
    }

    private static void finish(double[] values, boolean[] cuts, double origin, double limit)
    {
        double[] raw = values.clone();

        for (int i = 0; i < values.length; i++)
        {
            double sum = raw[i] * (RADIUS + 1);
            int weight = RADIUS + 1;

            for (int step = -1; step <= 1; step += 2)
            {
                for (int j = 1; j <= RADIUS; j++)
                {
                    int k = i + step * j;

                    if (k < 0 || k >= values.length || cuts[Math.max(k, k - step)])
                    {
                        break;
                    }

                    sum += raw[k] * (RADIUS + 1 - j);
                    weight += RADIUS + 1 - j;
                }
            }

            values[i] = clamp(origin + sum / weight, limit);
        }
    }

    private static double clamp(double value, double limit)
    {
        return Math.max(-limit, Math.min(limit, value));
    }
}
