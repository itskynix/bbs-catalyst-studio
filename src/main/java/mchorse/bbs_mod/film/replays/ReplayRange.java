package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;

import java.util.ArrayList;

public final class ReplayRange
{
    public static final int BLEND_IN = 6;
    public static final int BLEND_OUT = 10;

    public static boolean crossesAction(Clips actions, int start, int end)
    {
        for (Clip clip : actions.get())
        {
            int a = clip.tick.get();
            long b = (long) a + clip.duration.get();

            if (a < start && b > start || a < end && b > end)
            {
                return true;
            }
        }

        return false;
    }

    public static Replay merge(Replay source, ReplayKeyframes frames, Clips actions, int start, int end, int duration)
    {
        if (start < 0 || start >= end || end > duration || crossesAction(source.actions, start, end))
        {
            return null;
        }

        Replay draft = new Replay(source.getId());
        draft.fromData(source.toData());

        for (KeyframeChannel<?> input : frames.getChannels())
        {
            if (!input.isEmpty() && !replaceChannel(draft.keyframes, input, start, end, duration))
            {
                return null;
            }
        }

        draft.keyframes.mtrFrames.keySet().removeIf(tick -> tick >= start && tick < end);
        frames.mtrFrames.forEach((tick, frame) ->
        {
            if (tick >= start && tick < end)
            {
                draft.keyframes.mtrFrames.put(tick, frame.copy());
            }
        });

        replaceActions(draft.actions, actions, start, end);
        blendBoundaries(draft.keyframes, source.keyframes, start, end, duration);

        return draft;
    }

    static void blendBoundaries(ReplayKeyframes out, ReplayKeyframes old, int start, int end, int duration)
    {
        blend(out.x, old.x, start, end, duration, false);
        blend(out.y, old.y, start, end, duration, false);
        blend(out.z, old.z, start, end, duration, false);
        blend(out.pitch, old.pitch, start, end, duration, false);
        blend(out.yaw, old.yaw, start, end, duration, true);
        blend(out.headYaw, old.headYaw, start, end, duration, true);
        blend(out.bodyYaw, old.bodyYaw, start, end, duration, true);
    }

    static void blend(KeyframeChannel<Double> out, KeyframeChannel<Double> old, int start, int end, int duration, boolean angle)
    {
        if (out.isEmpty() || old.isEmpty())
        {
            return;
        }

        if (start > 0)
        {
            double delta = old.interpolate(start) - out.interpolate(start);
            double turns = angle ? Math.round(delta / 360D) * 360D : 0D;

            for (Keyframe<Double> key : out.getKeyframes())
            {
                if (key.getTick() >= start && key.getTick() < end)
                {
                    key.setValue(key.getValue() + turns + (delta - turns) * fade(key.getTick() - start, BLEND_IN));
                }
            }
        }

        if (end < duration)
        {
            double delta = out.interpolate(end - 1) - old.interpolate(end - 1);
            double turns = angle ? Math.round(delta / 360D) * 360D : 0D;

            for (Keyframe<Double> key : out.getKeyframes())
            {
                if (key.getTick() >= end)
                {
                    key.setValue(key.getValue() + turns + (delta - turns) * fade(key.getTick() - end + 1, BLEND_OUT));
                }
            }
        }
    }

    private static double fade(float offset, int length)
    {
        if (offset >= length)
        {
            return 0D;
        }

        double t = Math.max(0D, offset / (double) length);

        return 1D - t * t * (3D - 2D * t);
    }

    static void replaceActions(Clips destination, Clips actions, int start, int end)
    {
        for (Clip clip : new ArrayList<>(destination.get()))
        {
            if (clip.tick.get() >= start && clip.tick.get() < end)
            {
                destination.remove(clip);
            }
        }

        for (Clip clip : actions.get())
        {
            int tick = clip.tick.get();

            if (tick >= 0 && tick < end - start)
            {
                Clip copy = clip.copy();
                copy.tick.set(start + tick);
                copy.duration.set(Math.min(copy.duration.get(), end - start - tick));
                destination.addClip(copy);
            }
        }
    }

    private static boolean simple(Keyframe<?> key)
    {
        return key.getDuration() == 0F && key.getMotionShift() == 0F
            && (key.getInterpolation().getInterp() == Interpolations.LINEAR || key.getInterpolation().getInterp() == Interpolations.CONST);
    }

    private static boolean safeBoundary(KeyframeSegment<?> segment)
    {
        return segment == null || simple(segment.preA) && simple(segment.a) && simple(segment.b);
    }

    @SuppressWarnings("unchecked")
    private static <T> boolean replaceChannel(ReplayKeyframes frames, KeyframeChannel<T> input, int start, int end, int duration)
    {
        return replace((KeyframeChannel<T>) frames.get(input.getId()), input, start, end, duration);
    }

    static <T> boolean replace(KeyframeChannel<T> out, KeyframeChannel<T> input, int start, int end, int duration)
    {
        float before = Math.nextDown((float) start);
        KeyframeSegment<T> entry = out.find(before);
        KeyframeSegment<T> exit = out.find(end);

        if (!out.getLoops().isEmpty() || start > 0 && !safeBoundary(entry) || end < duration && !safeBoundary(exit))
        {
            return false;
        }

        T fallback = out.getFactory().createEmpty();
        T left = out.interpolate(before, fallback);
        T right = out.interpolate(end, fallback);

        if (out.isEmpty() && input.getKeyframes().stream().allMatch(k -> out.getFactory().compare(k.getValue(), fallback)))
        {
            return true;
        }

        out.getAllTyped().removeIf(k -> k.getTick() >= start && k.getTick() < end);

        if (start > 0 && (entry == null || entry.a.getTick() != before && entry.b.getTick() != before))
        {
            out.add(new Keyframe<>("", out.getFactory(), before, left));
        }

        for (Keyframe<T> key : input.getKeyframes())
        {
            if (key.getTick() >= start && key.getTick() < end)
            {
                Keyframe<T> sample = new Keyframe<>("", out.getFactory());
                sample.copy(key);
                out.add(sample);
            }
        }

        if (end < duration && (exit == null || exit.a.getTick() != end && exit.b.getTick() != end))
        {
            Keyframe<T> resume = new Keyframe<>("", out.getFactory(), end, right);

            if (exit != null)
            {
                resume.getInterpolation().copy(exit.a.getInterpolation());
            }

            out.add(resume);
        }

        out.sort();
        return true;
    }
}
