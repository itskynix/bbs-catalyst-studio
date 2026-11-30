package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.actions.types.item.UseItemActionClip;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.UseAction;

import java.util.ArrayList;
import java.util.List;

public class ReplayItemUse
{
    public static ItemUsePose.Use compute(Replay replay, float tick, boolean mainHand)
    {
        ItemStack displayed = mainHand
            ? itemAt(replay.keyframes.hotbar.get(replay.keyframes.getSelectedSlot(tick)), tick)
            : itemAt(replay.keyframes.offHand, tick);

        ItemUsePose.Use state = null;
        float latest = Float.NEGATIVE_INFINITY;
        List<Float> fires = new ArrayList<>();

        for (Clip clip : replay.actions.get())
        {
            if (!(clip instanceof UseItemActionClip useClip) || useClip.hand.get() != mainHand)
            {
                continue;
            }

            ItemStack clipStack = useClip.itemStack.get();
            UseAction action = displayed.getUseAction() != UseAction.NONE ? displayed.getUseAction() : clipStack.getUseAction();

            if (action == UseAction.NONE)
            {
                continue;
            }

            ItemStack timing = displayed.getUseAction() != UseAction.NONE ? displayed : clipStack;
            float window = useClip.duration.get() > 1 ? useClip.duration.get() : naturalWindow(action, timing);

            fires.clear();
            collectFires(useClip, tick, fires);

            for (float fire : fires)
            {
                if (tick < fire + window && fire > latest)
                {
                    latest = fire;
                    state = new ItemUsePose.Use(action, tick - fire, timing, window);
                }
            }
        }

        return state;
    }

    public static ItemStack itemAt(KeyframeChannel<ItemStack> channel, float tick)
    {
        KeyframeSegment<ItemStack> segment = channel.find(tick);

        return segment == null ? ItemStack.EMPTY : segment.a.getValue();
    }

    private static float naturalWindow(UseAction action, ItemStack stack)
    {
        switch (action)
        {
            case EAT:
            case DRINK:
                return VersionCompat.getMaxUseTime(stack, null) > 0 ? VersionCompat.getMaxUseTime(stack, null) : 32F;
            case CROSSBOW:
                return Math.max(1, VersionCompat.getPullTime(stack, null));
            case SPEAR:
                return 10F;
            default:
                return 20F;
        }
    }

    private static void collectFires(ActionClip clip, float tick, List<Float> fires)
    {
        if (!clip.enabled.get())
        {
            return;
        }

        int start = clip.tick.get();

        if (tick < start)
        {
            return;
        }

        int frequency = clip.frequency.get();

        if (frequency <= 0)
        {
            fires.add((float) start);
        }
        else
        {
            float inside = Math.min(tick, start + clip.duration.get() - 1) - start;

            for (int k = 0; k * frequency <= inside; k++)
            {
                fires.add((float) (start + k * frequency));
            }
        }
    }
}
