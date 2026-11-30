package mchorse.bbs_mod.actions.types.item;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.actions.SuperFakePlayer;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.mc.ValueItemStack;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;

public class ReleaseUseItemActionClip extends ItemActionClip
{
    public final ValueInt charge = new ValueInt("charge", 0, 0, 72000);

    public final ValueItemStack projectile = new ValueItemStack("projectile");

    public final ValueBoolean riptide = new ValueBoolean("riptide", false);

    public ReleaseUseItemActionClip()
    {
        super();

        this.add(this.charge);
        this.add(this.projectile);
        this.add(this.riptide);
    }

    @Override
    public void applyAction(LivingEntity actor, SuperFakePlayer player, Film film, Replay replay, int tick)
    {
        Hand hand = this.hand.get() ? Hand.MAIN_HAND : Hand.OFF_HAND;
        Hand other = this.hand.get() ? Hand.OFF_HAND : Hand.MAIN_HAND;
        ItemStack stack = this.itemStack.get().copy();
        ItemStack projectile = this.projectile.get();

        this.applyPositionRotation(player, replay, tick);

        if (this.riptide.get())
        {
            this.applyRiptide(actor, player, stack);

            return;
        }

        player.clearActiveItem();
        player.setStackInHand(hand, stack);

        if (!projectile.isEmpty())
        {
            player.setStackInHand(other, projectile.copy());
        }

        player.setCurrentHand(hand);
        stack.onStoppedUsing(player.getWorld(), player, Math.max(0, VersionCompat.getMaxUseTime(stack, player) - this.charge.get()));
        player.clearActiveItem();
        player.setStackInHand(hand, ItemStack.EMPTY);
        player.setStackInHand(other, ItemStack.EMPTY);
    }

    private void applyRiptide(LivingEntity actor, SuperFakePlayer player, ItemStack stack)
    {
        int level = VersionCompat.getRiptideLevel(stack, actor == null ? player : actor);
        SoundEvent sound = VersionCompat.getRiptideSound(level);

        if (actor instanceof PlayerEntity playerActor)
        {
            //? if >=1.21 {
            /*playerActor.useRiptide(20, 0F, stack);
            *///?} else {
            playerActor.useRiptide(20);
            //?}
        }
        else if (actor != null)
        {
            actor.riptideTicks = 20;
            actor.setLivingFlag(4, true);
        }

        player.getWorld().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundCategory.PLAYERS, 1F, 1F);
    }

    @Override
    protected Clip create()
    {
        return new ReleaseUseItemActionClip();
    }
}
