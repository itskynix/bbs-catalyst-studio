package mchorse.bbs_mod.api.compat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;

public final class VanillaAccess
{
    private VanillaAccess()
    {}

    public static ItemStack getActiveItemStack(LivingEntity entity)
    {
        return entity.activeItemStack;
    }

    public static void setActiveItemStack(LivingEntity entity, ItemStack stack)
    {
        entity.activeItemStack = stack;
    }

    public static int getItemUseTimeLeft(LivingEntity entity)
    {
        return entity.itemUseTimeLeft;
    }

    public static void setItemUseTimeLeft(LivingEntity entity, int ticks)
    {
        entity.itemUseTimeLeft = ticks;
    }

    public static void setLivingFlag(LivingEntity entity, int index, boolean value)
    {
        entity.setLivingFlag(index, value);
    }

    public static int getRiptideTicks(LivingEntity entity)
    {
        return entity.riptideTicks;
    }

    public static void setRiptideTicks(LivingEntity entity, int ticks)
    {
        entity.riptideTicks = ticks;
    }
}
