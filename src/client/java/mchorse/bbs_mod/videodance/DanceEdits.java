package mchorse.bbs_mod.videodance;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class DanceEdits
{
    private static final int BRIDGE = 40;
    private static final float FADE = 10F;

    public static List<DanceFrame> apply(List<DanceFrame> raw, TreeMap<Integer, DancePin> pins, int start)
    {
        List<DanceFrame> result = new ArrayList<>();

        for (DanceFrame frame : raw)
        {
            result.add(copy(frame));
        }

        for (Map.Entry<Integer, DancePin> entry : pins.entrySet())
        {
            int index = entry.getKey() - start;

            if (index >= 0 && index < result.size() && !raw.get(index).found)
            {
                place(result.get(index), entry.getValue());
            }
        }

        for (int i = 0; i < result.size(); i++)
        {
            Integer before = pins.floorKey(start + i);
            Integer after = pins.ceilingKey(start + i);

            if (!result.get(i).found && before != null && after != null && after - before <= BRIDGE)
            {
                place(result.get(i), sample(pins, start + i));
            }
        }

        for (int joint : DancePin.JOINTS)
        {
            TreeMap<Integer, float[]> moves = new TreeMap<>();
            TreeMap<Integer, float[]> places = new TreeMap<>();

            for (Map.Entry<Integer, DancePin> entry : pins.entrySet())
            {
                int index = entry.getKey() - start;
                DancePin pin = entry.getValue();

                if (index >= 0 && index < raw.size() && raw.get(index).found && pin.touched[joint])
                {
                    DanceFrame frame = raw.get(index);

                    if (frame.valid[joint])
                    {
                        moves.put(index, new float[] {pin.x[joint] * frame.width - frame.x[joint], pin.y[joint] * frame.height - frame.y[joint]});
                    }
                    else
                    {
                        places.put(index, new float[] {pin.x[joint] * frame.width, pin.y[joint] * frame.height});
                    }
                }
            }

            if (moves.isEmpty() && places.isEmpty())
            {
                continue;
            }

            for (int i = 0; i < result.size(); i++)
            {
                DanceFrame frame = result.get(i);
                if (!frame.found)
                {
                    continue;
                }

                if (!raw.get(i).valid[joint])
                {
                    float[] spot = spot(places, i);

                    if (spot != null)
                    {
                        frame.x[joint] = spot[0];
                        frame.y[joint] = spot[1];
                        frame.z[joint] = joint >= 7 ? frame.z[joint - 2] : frame.z[joint];
                        frame.valid[joint] = true;
                    }

                    continue;
                }

                float[] move = blend(moves, i);

                if (move == null)
                {
                    continue;
                }

                shift(frame, joint, move);

                for (int face = 1; joint == 0 && face <= 4; face++)
                {
                    shift(frame, face, move);
                }
            }
        }

        return result;
    }

    private static float[] spot(TreeMap<Integer, float[]> places, int index)
    {
        Map.Entry<Integer, float[]> before = places.floorEntry(index);
        Map.Entry<Integer, float[]> after = places.ceilingEntry(index);

        if (before != null && after != null && after.getKey() - before.getKey() <= BRIDGE)
        {
            int span = after.getKey() - before.getKey();
            float x = span == 0 ? 0F : (index - before.getKey()) / (float) span;

            return new float[] {
                before.getValue()[0] + (after.getValue()[0] - before.getValue()[0]) * x,
                before.getValue()[1] + (after.getValue()[1] - before.getValue()[1]) * x
            };
        }

        if (before != null && index - before.getKey() <= FADE)
        {
            return before.getValue();
        }

        return after != null && after.getKey() - index <= FADE ? after.getValue() : null;
    }

    private static void shift(DanceFrame frame, int joint, float[] move)
    {
        frame.x[joint] += move[0];
        frame.y[joint] += move[1];

    }

    private static float[] blend(TreeMap<Integer, float[]> moves, int index)
    {
        Map.Entry<Integer, float[]> before = moves.floorEntry(index);
        Map.Entry<Integer, float[]> after = moves.ceilingEntry(index);

        if (before != null && after != null && after.getKey() - before.getKey() <= BRIDGE)
        {
            int span = after.getKey() - before.getKey();
            float x = span == 0 ? 0F : (index - before.getKey()) / (float) span;

            return new float[] {
                before.getValue()[0] + (after.getValue()[0] - before.getValue()[0]) * x,
                before.getValue()[1] + (after.getValue()[1] - before.getValue()[1]) * x,
                1F
            };
        }

        float first = before == null ? 0F : Math.max(0F, 1F - (index - before.getKey()) / FADE);
        float second = after == null ? 0F : Math.max(0F, 1F - (after.getKey() - index) / FADE);
        float weight = Math.max(first, second);

        if (weight <= 0F)
        {
            return null;
        }

        float[] move = first >= second ? before.getValue() : after.getValue();

        return new float[] {move[0] * weight, move[1] * weight, weight};
    }

    private static void place(DanceFrame frame, DancePin pin)
    {
        for (int joint : DancePin.JOINTS)
        {
            frame.x[joint] = pin.x[joint] * frame.width;
            frame.y[joint] = pin.y[joint] * frame.height;
            frame.z[joint] = 0F;
            frame.valid[joint] = !pin.hidden[joint];
        }

        for (int face = 1; face <= 4; face++)
        {
            frame.x[face] = frame.x[0];
            frame.y[face] = frame.y[0];
        }

        frame.found = true;
    }

    static DanceFrame copy(DanceFrame source)
    {
        DanceFrame frame = new DanceFrame();

        System.arraycopy(source.x, 0, frame.x, 0, DanceFrame.JOINTS);
        System.arraycopy(source.y, 0, frame.y, 0, DanceFrame.JOINTS);
        System.arraycopy(source.z, 0, frame.z, 0, DanceFrame.JOINTS);
        System.arraycopy(source.depthConfidence, 0, frame.depthConfidence, 0, DanceFrame.JOINTS);
        System.arraycopy(source.score, 0, frame.score, 0, DanceFrame.JOINTS);
        System.arraycopy(source.valid, 0, frame.valid, 0, DanceFrame.JOINTS);
        frame.found = source.found;
        frame.cut = source.cut;
        frame.width = source.width;
        frame.height = source.height;

        return frame;
    }

    public static DancePin sample(TreeMap<Integer, DancePin> pins, int frame)
    {
        Map.Entry<Integer, DancePin> before = pins.floorEntry(frame);
        Map.Entry<Integer, DancePin> after = pins.ceilingEntry(frame);

        if (before == null || after == null || before.getKey().equals(after.getKey()))
        {
            Map.Entry<Integer, DancePin> only = before == null ? after : before;

            return only == null ? null : only.getValue().copy();
        }

        float x = (frame - before.getKey()) / (float) (after.getKey() - before.getKey());
        DancePin pin = before.getValue().copy();

        for (int joint = 0; joint < DanceFrame.JOINTS; joint++)
        {
            pin.x[joint] += (after.getValue().x[joint] - pin.x[joint]) * x;
            pin.y[joint] += (after.getValue().y[joint] - pin.y[joint]) * x;
            pin.touched[joint] = false;
            pin.hidden[joint] &= after.getValue().hidden[joint];
        }

        return pin;
    }
}
