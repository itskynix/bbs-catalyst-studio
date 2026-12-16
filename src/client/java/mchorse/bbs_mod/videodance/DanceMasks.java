package mchorse.bbs_mod.videodance;

import java.nio.FloatBuffer;
import java.util.Arrays;

final class DanceMasks
{
    private static final int[][] BONES = {{5, 7}, {7, 9}, {6, 8}, {8, 10}, {11, 13}, {13, 15}, {12, 14}, {14, 16}};

    static final class Sample
    {
        final float torso;
        final float noise;
        final boolean[] foreground = new boolean[DanceFrame.JOINTS];
        final boolean[] covered = new boolean[DanceFrame.JOINTS];

        Sample(float torso, float noise)
        {
            this.torso = torso;
            this.noise = noise;
        }
    }

    private final FloatBuffer depth;
    private final int width;
    private final int height;
    private final byte[] owner;
    private final float[] cost;
    private final float[] runnerUp;
    private final float[] patch = new float[225];

    private DanceMasks(FloatBuffer depth, int width, int height)
    {
        this.depth = depth;
        this.width = width;
        this.height = height;
        this.owner = new byte[width * height];
        this.cost = new float[width * height];
        this.runnerUp = new float[width * height];
        Arrays.fill(this.cost, Float.POSITIVE_INFINITY);
        Arrays.fill(this.runnerUp, Float.POSITIVE_INFINITY);
    }

    static void measure(FloatBuffer depth, int width, int height, DanceFrame[] people)
    {
        DanceMasks masks = new DanceMasks(depth, width, height);
        Body[] bodies = new Body[people.length];

        for (int i = 0; i < people.length; i++)
        {
            DanceFrame frame = people[i];

            if (frame.found && frame.valid[5] && frame.valid[6] && frame.valid[11] && frame.valid[12])
            {
                Body body = masks.new Body(frame, i + 1);

                if (body.seed())
                {
                    bodies[i] = body;
                    body.paint();
                }
            }
        }

        for (int i = 0; i < masks.owner.length; i++)
        {
            if (masks.runnerUp[i] - masks.cost[i] < 0.08F)
            {
                masks.owner[i] = 0;
            }
        }

        for (Body body : bodies)
        {
            if (body != null)
            {
                body.read();
            }
        }
    }

    private final class Body
    {
        private final DanceFrame frame;
        private final byte id;
        private final float[] x = new float[DanceFrame.JOINTS];
        private final float[] y = new float[DanceFrame.JOINTS];
        private final float sx;
        private final float sy;
        private final float hx;
        private final float hy;
        private final float size;
        private Sample sample;

        Body(DanceFrame frame, int id)
        {
            this.frame = frame;
            this.id = (byte) id;

            for (int j = 0; j < this.x.length; j++)
            {
                this.x[j] = frame.x[j] * width / frame.width;
                this.y[j] = frame.y[j] * height / frame.height;
            }

            this.sx = (this.x[5] + this.x[6]) * 0.5F;
            this.sy = (this.y[5] + this.y[6]) * 0.5F;
            this.hx = (this.x[11] + this.x[12]) * 0.5F;
            this.hy = (this.y[11] + this.y[12]) * 0.5F;
            this.size = (float) Math.hypot(this.sx - this.hx, this.sy - this.hy);
        }

        boolean seed()
        {
            if (this.size < 10F || !Float.isFinite(this.size))
            {
                return false;
            }

            int count = 0;

            for (int step = 1; step <= 5; step++)
            {
                float t = step / 6F;

                count = collect(this.sx + (this.hx - this.sx) * t, this.sy + (this.hy - this.sy) * t, 2, count, 0);
            }

            if (count < 25)
            {
                return false;
            }

            Arrays.sort(patch, 0, count);
            float centre = patch[count / 2];
            float spread = patch[count * 3 / 4] - patch[count / 4];

            if (centre <= 0F || spread > centre * 0.18F)
            {
                return false;
            }

            this.sample = new Sample(centre, Math.max(centre * 0.025F, spread * 1.5F));

            return true;
        }

        void paint()
        {
            this.segment(this.sx, this.sy, this.hx, this.hy, this.size * 0.32F);

            for (int[] bone : BONES)
            {
                int a = bone[0];
                int b = bone[1];

                if (this.frame.valid[a] && this.frame.valid[b])
                {
                    this.segment(this.x[a], this.y[a], this.x[b], this.y[b], Math.max(2F, this.size * (a < 11 ? 0.1F : 0.14F)));
                }
            }
        }

        private void segment(float ax, float ay, float bx, float by, float radius)
        {
            int left = Math.max(0, (int) (Math.min(ax, bx) - radius));
            int right = Math.min(width - 1, (int) (Math.max(ax, bx) + radius));
            int top = Math.max(0, (int) (Math.min(ay, by) - radius));
            int bottom = Math.min(height - 1, (int) (Math.max(ay, by) + radius));
            float tolerance = Math.max(this.sample.torso * 0.22F, this.sample.noise * 2F);

            for (int row = top; row <= bottom; row++)
            {
                for (int col = left; col <= right; col++)
                {
                    int index = row * width + col;
                    float difference = Math.abs(depth.get(index) - this.sample.torso) / tolerance;

                    if (!(difference < 1F))
                    {
                        continue;
                    }

                    float distance = (float) DanceRetargeter.segment(col, row, ax, ay, bx, by) / radius;
                    float score = difference + distance * 0.35F;

                    if (distance > 1F || score >= cost[index] && owner[index] == this.id)
                    {
                        continue;
                    }

                    if (score < cost[index])
                    {
                        if (owner[index] != this.id)
                        {
                            runnerUp[index] = cost[index];
                        }

                        cost[index] = score;
                        owner[index] = this.id;
                    }
                    else
                    {
                        runnerUp[index] = Math.min(runnerUp[index], score);
                    }
                }
            }
        }

        void read()
        {
            int radius = Math.max(1, Math.min(6, Math.round(this.size * 0.055F)));
            int minimum = (2 * radius + 1) * (2 * radius + 1) / 2 + 1;
            int centre = collect((this.sx + this.hx) / 2F, (this.sy + this.hy) / 2F, radius, 0, this.id);

            if (centre < minimum)
            {
                return;
            }

            for (int[] bone : BONES)
            {
                int j = bone[1];

                if (!this.frame.valid[j])
                {
                    continue;
                }

                int count = collect(this.x[j], this.y[j], radius, 0, this.id);

                if (count >= minimum)
                {
                    Arrays.sort(patch, 0, count);
                    this.sample.foreground[j] = patch[count / 4] > this.sample.torso + 2F * this.sample.noise;
                }
                else
                {
                    this.sample.covered[j] = collect(this.x[j], this.y[j], radius, 0, -this.id) >= minimum;
                }
            }

            this.frame.surface = this.sample;
        }
    }

    private int collect(float x, float y, int radius, int count, int id)
    {
        int cx = Math.round(x);
        int cy = Math.round(y);

        for (int row = Math.max(0, cy - radius); row <= Math.min(this.height - 1, cy + radius); row++)
        {
            for (int col = Math.max(0, cx - radius); col <= Math.min(this.width - 1, cx + radius); col++)
            {
                int index = row * this.width + col;
                int label = this.owner[index];
                float value = this.depth.get(index);

                if (value > 0F && Float.isFinite(value) && (id == 0 || label == id || id < 0 && label > 0 && label != -id))
                {
                    this.patch[count++] = value;
                }
            }
        }

        return count;
    }
}
