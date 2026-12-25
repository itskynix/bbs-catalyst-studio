package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.MCEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.UseAction;

public class ItemUsePose
{
    public record Use(UseAction action, float elapsed, ItemStack stack, float window)
    {}

    public interface Source
    {
        public Use get(IEntity entity, boolean mainHand);
    }

    private static Source source;
    private static boolean suppressed;

    public static void setSource(Source source)
    {
        ItemUsePose.source = source;
    }

    public static void setSuppressed(boolean suppressed)
    {
        ItemUsePose.suppressed = suppressed;
    }

    public static Use get(IEntity entity, boolean mainHand)
    {
        return get(entity, mainHand, 0F);
    }

    public static Use get(IEntity entity, boolean mainHand, float transition)
    {
        if (suppressed || entity == null)
        {
            return null;
        }

        Use use = source == null ? null : source.get(entity, mainHand);

        return use == null ? live(entity, mainHand, transition) : use;
    }

    private static Use live(IEntity entity, boolean mainHand, float transition)
    {
        if (!(entity instanceof MCEntity mc) || !(mc.getMcEntity() instanceof LivingEntity living) || !living.isUsingItem())
        {
            return null;
        }

        if ((living.getActiveHand() == Hand.MAIN_HAND) != mainHand)
        {
            return null;
        }

        ItemStack stack = living.getActiveItem();
        UseAction action = stack.getUseAction();

        return action == UseAction.NONE ? null : new Use(action, living.getItemUseTime() + transition, stack, VersionCompat.getMaxUseTime(stack, living));
    }
}
