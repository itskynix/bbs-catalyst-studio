package mchorse.bbs_mod.mixin;

import mchorse.bbs_mod.utils.VersionCompat;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.actions.types.AttackActionClip;
import mchorse.bbs_mod.actions.types.item.ReleaseUseItemActionClip;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.RangedWeaponItem;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LivingEntityMixin
{
    @Inject(method = "applyDamage", at = @At("HEAD"))
    public void onApplyDamage(DamageSource source, float amount, CallbackInfo info)
    {
        Entity attacker = source.getAttacker();

        //? if >=1.21 {
        /*boolean direct = source.isDirect();
        *///?} else {
        boolean direct = !source.isIndirect();
        //?}

        if (direct && attacker != null && attacker.getClass() == ServerPlayerEntity.class)
        {
            BBSMod.getActions().addAction((ServerPlayerEntity) attacker, () ->
            {
                AttackActionClip clip = new AttackActionClip();

                clip.damage.set(amount);

                return clip;
            });
        }
    }

    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    public void onStopUsingItem(CallbackInfo info)
    {
        if ((Object) this instanceof ServerPlayerEntity player && player.getClass() == ServerPlayerEntity.class)
        {
            ItemStack active = player.getActiveItem();

            if (active.isEmpty())
            {
                return;
            }

            boolean mainHand = player.getActiveHand() == Hand.MAIN_HAND;
            int charge = VersionCompat.getMaxUseTime(active, player) - player.getItemUseTimeLeft();
            ItemStack stack = active.copy();
            ItemStack recordedProjectile = player.getProjectileType(active).copy();

            if (recordedProjectile.isEmpty() && stack.getItem() instanceof RangedWeaponItem && player.getAbilities().creativeMode)
            {
                recordedProjectile = new ItemStack(Items.ARROW);
            }

            ItemStack projectile = recordedProjectile;

            boolean riptide = charge >= 10 && VersionCompat.getRiptideLevel(active, player) > 0 && player.isTouchingWaterOrRain();

            BBSMod.getActions().addAction(player, () ->
            {
                ReleaseUseItemActionClip clip = new ReleaseUseItemActionClip();

                clip.itemStack.set(stack);
                clip.hand.set(mainHand);
                clip.charge.set(charge);
                clip.projectile.set(projectile);
                clip.riptide.set(riptide);

                return clip;
            });
        }
    }
}