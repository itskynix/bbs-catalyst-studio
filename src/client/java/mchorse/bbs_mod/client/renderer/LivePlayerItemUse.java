package mchorse.bbs_mod.client.renderer;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.cubic.animation.ItemUsePose;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

public class LivePlayerItemUse
{
    private static ItemUsePose.Use use;
    private static Hand hand = Hand.MAIN_HAND;

    private static boolean drawing;

    public static void apply(LivingEntity player, ItemUsePose.Use mainUse, ItemUsePose.Use offUse)
    {
        if (player != MinecraftClient.getInstance().player)
        {
            return;
        }

        ItemUsePose.Use active = mainUse == null ? offUse : mainUse;
        Hand activeHand = mainUse == null ? Hand.OFF_HAND : Hand.MAIN_HAND;

        if (active == null || player.getStackInHand(activeHand).isEmpty())
        {
            clear();

            return;
        }

        use = active;
        hand = activeHand;
        drawing = true;
    }

    public static void endFrame()
    {
        drawing = false;
    }

    public static void clear()
    {
        use = null;
        drawing = false;
    }

    public static boolean answersFor(LivingEntity entity)
    {
        return drawing && use != null && entity == MinecraftClient.getInstance().player;
    }

    public static Hand getHand()
    {
        return hand;
    }

    public static ItemStack getStack()
    {
        LivingEntity player = MinecraftClient.getInstance().player;

        return player == null ? ItemStack.EMPTY : player.getStackInHand(hand);
    }

    public static int getTimeLeft()
    {
        return Math.max(0, VersionCompat.getMaxUseTime(getStack(), null) - (int) Math.floor(use.elapsed()) - 1);
    }
}
