package mchorse.bbs_mod.videodance;

import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class DanceCameraSolver
{
    public static final double FOV = 50D;

    private static final int[][] PAIRS = {{5, 6}, {11, 12}, {13, 14}, {15, 16}};

    public static class Shot
    {
        public final int start;
        public final Vector3d[] positions;

        public Shot(int start, int length)
        {
            this.start = start;
            this.positions = new Vector3d[length];
        }
    }

    public static List<Shot> solve(List<List<DanceFrame>> dancers, Vector3d[][][] points, double yaw)
    {
        int count = dancers.get(0).size();
        Vector3d right = new Vector3d(Math.cos(yaw), 0D, Math.sin(yaw));
        Vector3d forward = new Vector3d(Math.sin(yaw), 0D, -Math.cos(yaw));
        List<Shot> shots = new ArrayList<>();
        Vector3d held = null;
        int start = 0;

        for (int i = 1; i <= count; i++)
        {
            if (i < count && !dancers.get(0).get(i).cut)
            {
                continue;
            }

            Shot shot = new Shot(start, i - start);
            Vector3d[] solved = new Vector3d[i - start];
            boolean any = false;

            for (int j = start; j < i; j++)
            {
                solved[j - start] = fit(pairs(dancers, points, j, right, forward), right, forward);
                any |= solved[j - start] != null;
            }

            if (any)
            {
                smooth(solved, shot.positions);
                held = shot.positions[shot.positions.length - 1];
            }
            else if (held != null)
            {
                Arrays.fill(shot.positions, held);
            }

            shots.add(shot);
            start = i;
        }

        Vector3d first = null;

        for (int i = shots.size() - 1; i >= 0; i--)
        {
            Vector3d[] positions = shots.get(i).positions;

            if (positions[0] != null)
            {
                first = positions[0];
            }
            else if (first != null)
            {
                Arrays.fill(positions, first);
            }
        }

        return first == null ? null : shots;
    }

    private static List<double[]> pairs(List<List<DanceFrame>> dancers, Vector3d[][][] points, int index, Vector3d right, Vector3d forward)
    {
        List<double[]> pairs = new ArrayList<>();

        for (int d = 0; d < dancers.size(); d++)
        {
            DanceFrame frame = dancers.get(d).get(index);

            if (points[d] == null || !frame.found || frame.height <= 0F)
            {
                continue;
            }

            Vector3d[] joints = points[d][index];
            double focal = frame.height / 2D / Math.tan(Math.toRadians(FOV) / 2D);

            if (frame.valid[3] && frame.valid[4])
            {
                pairs.add(pair(frame, joints[0], (frame.x[3] + frame.x[4]) / 2D, (frame.y[3] + frame.y[4]) / 2D, focal, right, forward));
            }
            else if (frame.valid[0])
            {
                pairs.add(pair(frame, joints[0], frame.x[0], frame.y[0], focal, right, forward));
            }

            for (int i = 0; i < PAIRS.length; i++)
            {
                int a = PAIRS[i][0];
                int b = PAIRS[i][1];

                if (frame.valid[a] && frame.valid[b])
                {
                    pairs.add(pair(frame, joints[i + 1], (frame.x[a] + frame.x[b]) / 2D, (frame.y[a] + frame.y[b]) / 2D, focal, right, forward));
                }
            }
        }

        return pairs;
    }

    private static double[] pair(DanceFrame frame, Vector3d point, double u, double v, double focal, Vector3d right, Vector3d forward)
    {
        return new double[] {
            point.dot(right),
            point.y,
            point.dot(forward),
            (u - frame.width / 2D) / focal,
            (v - frame.height / 2D) / focal
        };
    }

    private static Vector3d fit(List<double[]> pairs, Vector3d right, Vector3d forward)
    {
        if (pairs.size() < 2)
        {
            return null;
        }

        double lowU = Double.MAX_VALUE;
        double highU = -Double.MAX_VALUE;
        double lowV = Double.MAX_VALUE;
        double highV = -Double.MAX_VALUE;
        double du = 0D;
        double dv = 0D;
        double square = 0D;
        double first = 0D;
        double second = 0D;
        double third = 0D;

        for (double[] pair : pairs)
        {
            double x = pair[0] - pair[3] * pair[2];
            double y = pair[1] + pair[4] * pair[2];

            lowU = Math.min(lowU, pair[3]);
            highU = Math.max(highU, pair[3]);
            lowV = Math.min(lowV, pair[4]);
            highV = Math.max(highV, pair[4]);
            du += pair[3];
            dv += pair[4];
            square += pair[3] * pair[3] + pair[4] * pair[4];
            first += x;
            second += y;
            third += -pair[3] * x + pair[4] * y;
        }

        if (Math.max(highU - lowU, highV - lowV) < 0.04D)
        {
            return null;
        }

        int size = pairs.size();
        Matrix3d normal = new Matrix3d(
            size, 0D, -du,
            0D, size, dv,
            -du, dv, square
        );

        if (Math.abs(normal.determinant()) < 1.0E-6D)
        {
            return null;
        }

        Vector3d result = normal.invert().transform(new Vector3d(first, second, third));
        double lowest = Double.MAX_VALUE;

        for (double[] pair : pairs)
        {
            double depth = pair[2] - result.z;

            if (depth < 0.5D || depth > 64D)
            {
                return null;
            }

            lowest = Math.min(lowest, pair[1]);
        }

        Vector3d position = new Vector3d(right).mul(result.x).add(new Vector3d(forward).mul(result.z));

        position.y = Math.max(result.y, lowest - 0.3D);

        return position;
    }

    private static void smooth(Vector3d[] solved, Vector3d[] result)
    {
        int length = solved.length;
        double[][] axes = new double[3][length];
        int last = -1;

        for (int i = 0; i < length; i++)
        {
            if (solved[i] == null)
            {
                continue;
            }

            for (int j = last + 1; j <= i; j++)
            {
                Vector3d value = last < 0 ? solved[i] : new Vector3d(solved[last]).lerp(solved[i], (j - last) / (double) (i - last));

                axes[0][j] = value.x;
                axes[1][j] = value.y;
                axes[2][j] = value.z;
            }

            last = i;
        }

        for (int j = last + 1; j < length; j++)
        {
            axes[0][j] = solved[last].x;
            axes[1][j] = solved[last].y;
            axes[2][j] = solved[last].z;
        }

        for (int axis = 0; axis < 3; axis++)
        {
            axes[axis] = gaussian(median(axes[axis], 4), 4D);
        }

        for (int i = 0; i < length; i++)
        {
            result[i] = new Vector3d(axes[0][i], axes[1][i], axes[2][i]);
        }
    }

    private static double[] median(double[] values, int radius)
    {
        double[] result = new double[values.length];

        for (int i = 0; i < values.length; i++)
        {
            double[] window = Arrays.copyOfRange(values, Math.max(0, i - radius), Math.min(values.length, i + radius + 1));

            Arrays.sort(window);
            result[i] = window[window.length / 2];
        }

        return result;
    }

    private static double[] gaussian(double[] values, double sigma)
    {
        int radius = (int) Math.ceil(sigma * 3D);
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

    public static boolean[] keyframes(Vector3d[] positions, double tolerance)
    {
        boolean[] keep = new boolean[positions.length];

        keep[0] = true;
        keep[positions.length - 1] = true;
        split(positions, keep, 0, positions.length - 1, tolerance);

        return keep;
    }

    private static void split(Vector3d[] positions, boolean[] keep, int from, int to, double tolerance)
    {
        double worst = tolerance;
        int index = -1;

        for (int i = from + 1; i < to; i++)
        {
            double error = new Vector3d(positions[from]).lerp(positions[to], (i - from) / (double) (to - from)).distance(positions[i]);

            if (error > worst)
            {
                worst = error;
                index = i;
            }
        }

        if (index >= 0)
        {
            keep[index] = true;
            split(positions, keep, from, index, tolerance);
            split(positions, keep, index, to, tolerance);
        }
    }
}
