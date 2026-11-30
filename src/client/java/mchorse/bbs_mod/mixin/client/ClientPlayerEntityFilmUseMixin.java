package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityFilmUseMixin
{
    @Inject(method = "isUsingItem", at = @At("HEAD"), cancellable = true)
    private void bbsFilmIsUsingItem(CallbackInfoReturnable<Boolean> info)
    {
        LivingEntity self = (LivingEntity) (Object) this;

        if (LivePlayerItemUse.answersFor(self) || mchorse.bbs_mod.recap.RecapScene.isLendingItemUse(self))
        {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "getActiveHand", at = @At("HEAD"), cancellable = true)
    private void bbsFilmGetActiveHand(CallbackInfoReturnable<Hand> info)
    {
        LivingEntity self = (LivingEntity) (Object) this;

        if (LivePlayerItemUse.answersFor(self))
        {
            info.setReturnValue(LivePlayerItemUse.getHand());
        }
        else if (mchorse.bbs_mod.recap.RecapScene.isLendingItemUse(self))
        {
            info.setReturnValue(mchorse.bbs_mod.recap.RecapScene.lentUseHand());
        }
    }
}
