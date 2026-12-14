package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.actions.types.SwipeActionClip;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ReplayRangeTest
{
    public static void main(String[] args)
    {
        KeyframeFactories.setup();
        KeyframeChannel<Double> source = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
        KeyframeChannel<Double> input = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
        source.insert(0, 0D);
        source.insert(20, 40D);
        input.insert(5, 80D);
        input.insert(6, 90D);
        require(ReplayRange.replace(source, input, 5, 7, 21));

        for (int step = 0; step <= 80; step++)
        {
            float time = step / 4F;
            if (time < 5F || time >= 7F)
            {
                require(Math.abs(source.interpolate(time) - 2D * time) < 0.0001D);
            }
        }

        require(source.interpolate(5) == 80D && source.interpolate(6) == 90D);
        require(source.getLength() == 20D);
        double resume = source.interpolate(7);
        source.fromData(source.toData());
        require(source.interpolate(5) == 80D && source.interpolate(7) == resume);
        KeyframeChannel<Integer> slots = new KeyframeChannel<>("selected_slot", KeyframeFactories.INTEGER);
        KeyframeChannel<Integer> changes = new KeyframeChannel<>("selected_slot", KeyframeFactories.INTEGER);
        slots.insert(0, 2);
        slots.insert(8, 4);
        changes.insert(5, 7);
        require(ReplayRange.replace(slots, changes, 5, 7, 21));
        require(slots.interpolate(4) == 2 && slots.interpolate(5) == 7 && slots.interpolate(7) == 2 && slots.interpolate(8) == 4);
        source.get(0).getInterpolation().setInterp(Interpolations.BEZIER);
        int count = source.getKeyframes().size();
        require(!ReplayRange.replace(source, input, 2, 3, 21));
        require(source.getKeyframes().size() == count);

        Clips original = new Clips("", null);
        Clips take = new Clips("", null);
        Clip left = add(original, 0, 5);
        add(original, 5, 2);
        Clip right = add(original, 7, 4);
        require(!ReplayRange.crossesAction(original, 5, 7));
        require(ReplayRange.crossesAction(original, 4, 7));
        require(ReplayRange.crossesAction(original, 5, 8));
        add(take, 1, 4);
        add(take, 2, 1);
        ReplayRange.replaceActions(original, take, 5, 7);
        require(original.get().size() == 3);
        require(original.get(0) == left && original.get(1) == right);
        require(original.get(2).tick.get() == 6 && original.get(2).duration.get() == 1);
        require(take.get(0).tick.get() == 1 && take.get(0).duration.get() == 4);

        KeyframeChannel<Double> before = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
        KeyframeChannel<Double> after = new KeyframeChannel<>("x", KeyframeFactories.DOUBLE);
        KeyframeChannel<Double> oldYaw = new KeyframeChannel<>("yaw", KeyframeFactories.DOUBLE);
        KeyframeChannel<Double> newYaw = new KeyframeChannel<>("yaw", KeyframeFactories.DOUBLE);

        for (int tick = 0; tick < 30; tick++)
        {
            before.insert(tick, (double) tick);
            after.insert(tick, tick >= 10 && tick < 20 ? tick + 50D : tick);
            oldYaw.insert(tick, 170D);
            newYaw.insert(tick, tick >= 10 && tick < 20 ? -185D : 170D);
        }

        ReplayRange.blend(after, before, 10, 20, 30, false);
        require(Math.abs(after.interpolate(9) - 9D) < 1E-9D && Math.abs(after.interpolate(10) - 10D) < 1E-9D);
        require(Math.abs(after.interpolate(10 + ReplayRange.BLEND_IN) - 66D) < 1E-9D);
        require(after.interpolate(20) > 60D && after.interpolate(20) < 69D);
        require(Math.abs(after.interpolate(19 + ReplayRange.BLEND_OUT) - 29D) < 1E-9D);

        for (int tick = 1; tick < 30; tick++)
        {
            require(Math.abs(after.interpolate(tick) - after.interpolate(tick - 1)) < 15D);
        }

        ReplayRange.blend(newYaw, oldYaw, 10, 20, 30, true);
        require(Math.abs(newYaw.interpolate(10) - 170D) < 1E-9D);
        require(Math.abs(newYaw.interpolate(16) - 175D) < 1E-9D);

        for (int tick = 1; tick < 30; tick++)
        {
            require(Math.abs(newYaw.interpolate(tick) - newYaw.interpolate(tick - 1)) < 5D);
        }

        System.out.println("ReplayRangeTest OK");
    }

    private static Clip add(Clips clips, int tick, int duration)
    {
        Clip clip = new SwipeActionClip();
        clip.tick.set(tick);
        clip.duration.set(duration);
        clips.addClip(clip);
        return clip;
    }

    private static void require(boolean result)
    {
        if (!result)
        {
            throw new AssertionError();
        }
    }
}
