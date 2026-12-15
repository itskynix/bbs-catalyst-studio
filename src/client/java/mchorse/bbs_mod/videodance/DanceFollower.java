package mchorse.bbs_mod.videodance;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class DanceFollower
{
    private static final int PATIENCE = 8;
    private static final float SAME = 0.35F;

    public static void follow(float[][][] boxes, float[][][] tracked, int slot, List<DanceTracker.Sight> sights, TreeMap<Integer, DancePin> pins, int start, float width, float height)
    {
        int count = sights.size();
        TreeMap<Integer, float[]> anchors = new TreeMap<>();
        TreeMap<Integer, Integer> sources = new TreeMap<>();

        for (Map.Entry<Integer, DancePin> entry : pins.entrySet())
        {
            int index = entry.getKey() - start;

            if (index >= 0 && index < count)
            {
                float[] box = entry.getValue().box(width, height);

                anchors.put(index, box);
                sources.put(index, source(tracked[index], box));
            }
        }

        if (anchors.isEmpty())
        {
            return;
        }

        int first = anchors.firstKey();

        walk(boxes, slot, sights, anchors, first, count, 1);
        walk(boxes, slot, sights, anchors, first, -1, -1);

        for (int i = 0; i < count; i++)
        {
            int source = sources.get(nearestAnchor(sights, anchors, i));

            if (source < 0)
            {
                continue;
            }

            float[] anchor = anchors.get(i);

            if (anchor == null)
            {
                boxes[i][slot] = tracked[i][source];
            }
        }
    }

    private static int source(float[][] tracked, float[] box)
    {
        int best = -1;
        float overlap = SAME;

        for (int i = 0; i < tracked.length; i++)
        {
            float value = tracked[i] == null ? 0F : DanceTracker.overlap(tracked[i], box);

            if (value > overlap)
            {
                overlap = value;
                best = i;
            }
        }

        return best;
    }

    private static int nearestAnchor(List<DanceTracker.Sight> sights, TreeMap<Integer, float[]> anchors, int frame)
    {
        Integer before = anchors.floorKey(frame);
        Integer after = anchors.ceilingKey(frame);

        if (before == null)
        {
            return after;
        }

        if (after == null)
        {
            return before;
        }

        for (int i = before + 1; i <= after; i++)
        {
            if (sights.get(i).isCut())
            {
                return frame < i ? before : after;
            }
        }

        return frame - before <= after - frame ? before : after;
    }

    private static void walk(float[][][] boxes, int slot, List<DanceTracker.Sight> sights, TreeMap<Integer, float[]> anchors, int from, int to, int step)
    {
        float[] last = anchors.get(from);
        int missed = 0;

        for (int i = from; i != to; i += step)
        {
            float[] anchor = anchors.get(i);
            boolean cut = i != from && sights.get(step > 0 ? i : i + 1).isCut();
            float[] found;

            if (anchor != null)
            {
                found = best(sights.get(i).getBoxes(), anchor, SAME);
                found = found == null ? anchor : found;
            }
            else
            {
                found = best(sights.get(i).getBoxes(), last, 0.2F);

                if (found == null && cut)
                {
                    found = closest(sights.get(i).getBoxes(), last);
                }
            }

            if (found != null)
            {
                last = found;
                missed = 0;
                boxes[i][slot] = found;
            }
            else
            {
                missed += 1;
                boxes[i][slot] = !cut && missed <= PATIENCE ? last : null;
            }
        }
    }

    private static float[] best(List<float[]> boxes, float[] target, float least)
    {
        float[] best = null;
        float overlap = least;

        for (float[] box : boxes)
        {
            float value = DanceTracker.overlap(box, target);

            if (value > overlap)
            {
                overlap = value;
                best = box;
            }
        }

        return best;
    }

    private static float[] closest(List<float[]> boxes, float[] target)
    {
        float[] best = null;
        double distance = Double.MAX_VALUE;
        float height = target[3] - target[1];

        for (float[] box : boxes)
        {
            float ratio = (box[3] - box[1]) / height;
            double away = Math.abs((box[0] + box[2]) - (target[0] + target[2])) / 2D;

            if (ratio > 0.6F && ratio < 1.6F && away < distance)
            {
                distance = away;
                best = box;
            }
        }

        return best;
    }
}
