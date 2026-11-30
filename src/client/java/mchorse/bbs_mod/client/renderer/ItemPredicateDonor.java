package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class ItemPredicateDonor
{
    private static ArmorStandEntity donor;

    public static LivingEntity get(ItemStack stack, ItemUsePose.Use use)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null || stack.isEmpty())
        {
            return null;
        }

        if (donor == null || donor.getWorld() != mc.world)
        {
            donor = new ArmorStandEntity(mc.world, 0D, 0D, 0D);

            donor.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.BOW));
            donor.setCurrentHand(Hand.MAIN_HAND);

            donor.setLivingFlag(1, true);
        }

        donor.activeItemStack = stack;
        donor.itemUseTimeLeft = Math.max(0, Math.round(VersionCompat.getMaxUseTime(stack, null) - use.elapsed()));

        return donor;
    }
}
