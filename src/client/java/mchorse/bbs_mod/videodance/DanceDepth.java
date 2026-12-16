package mchorse.bbs_mod.videodance;

import java.nio.FloatBuffer;
import java.util.List;

final class DanceDepth
{
    private static final int WINDOW = 4;
    private static final float TRUST = 0.25F;

    static float confidence(FloatBuffer scores, int offset, int bins, int best)
    {
        int radius = Math.max(1, bins / 44);
        float peak = scores.get(offset + best);
        float floor = peak;
        float rival = -Float.MAX_VALUE;

        for (int i = 0; i < bins; i++)
        {
            float score = scores.get(offset + i);

            floor = Math.min(floor, score);

            if (Math.abs(i - best) > radius)
            {
                rival = Math.max(rival, score);
            }
        }

        return peak > floor && rival >= floor ? (peak - rival) / (peak - floor) : 0F;
    }

    static void stabilize(List<DanceFrame> raw, List<DanceFrame> edited)
    {
        for (int i = 0; i < raw.size(); i++)
        {
            DanceFrame source = raw.get(i);
            DanceFrame target = edited.get(i);

            for (int joint = 7; joint <= 16; joint++)
            {
                if (joint == 11 || joint == 12 || !visible(source, joint) || !visible(target, joint))
                {
                    continue;
                }

                int left = neighbor(raw, i, joint, -1);
                int right = neighbor(raw, i, joint, 1);
                float delta = relative(source, joint);

                if (left >= 0 && right >= 0)
                {
                    float a = relative(raw.get(left), joint);
                    float b = relative(raw.get(right), joint);
                    float prediction = a + (b - a) * (i - left) / (right - left);
                    float trust = quality(source, joint);
                    boolean spike = left == i - 1 && right == i + 1 && Math.abs(a - b) < 0.06F
                        && a * b > 0F && delta * prediction < 0F && Math.abs(delta - prediction) > 0.12F;

                    if (spike || trust < TRUST)
                    {
                        float keep = spike ? Math.min(0.1F, trust / TRUST) : trust / TRUST;

                        delta = prediction + (delta - prediction) * keep;
                    }
                }

                target.z[joint] = target.z[joint - 2] + delta;
            }
        }
    }

    private static int neighbor(List<DanceFrame> frames, int index, int joint, int step)
    {
        for (int distance = 1; distance <= WINDOW; distance++)
        {
            int i = index + distance * step;

            if (i < 0 || i >= frames.size() || frames.get(Math.max(i, i - step)).cut)
            {
                break;
            }

            DanceFrame frame = frames.get(i);

            if (visible(frame, joint) && quality(frame, joint) >= TRUST)
            {
                return i;
            }
        }

        return -1;
    }

    private static boolean visible(DanceFrame frame, int joint)
    {
        return frame.found && frame.valid[joint] && frame.valid[joint - 2];
    }

    private static float quality(DanceFrame frame, int joint)
    {
        return Math.min(frame.depthConfidence[joint], frame.depthConfidence[joint - 2]);
    }

    private static float relative(DanceFrame frame, int joint)
    {
        return frame.z[joint] - frame.z[joint - 2];
    }
}
