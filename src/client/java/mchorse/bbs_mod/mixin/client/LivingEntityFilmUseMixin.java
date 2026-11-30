package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.renderer.LivePlayerItemUse;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityFilmUseMixin
{
    @Inject(method = "getActiveItem", at = @At("HEAD"), cancellable = true)
    private void bbsFilmGetActiveItem(CallbackInfoReturnable<ItemStack> info)
    {
        LivingEntity self = (LivingEntity) (Object) this;

        if (LivePlayerItemUse.answersFor(self))
        {
            info.setReturnValue(LivePlayerItemUse.getStack());
        }
        else if (mchorse.bbs_mod.recap.RecapScene.isLendingItemUse(self))
        {
            info.setReturnValue(mchorse.bbs_mod.recap.RecapScene.lentUseStack());
        }
    }

    @Inject(method = "getItemUseTimeLeft", at = @At("HEAD"), cancellable = true)
    private void bbsFilmGetItemUseTimeLeft(CallbackInfoReturnable<Integer> info)
    {
        LivingEntity self = (LivingEntity) (Object) this;

        if (LivePlayerItemUse.answersFor(self))
        {
            info.setReturnValue(LivePlayerItemUse.getTimeLeft());
        }
        else if (mchorse.bbs_mod.recap.RecapScene.isLendingItemUse(self))
        {
            info.setReturnValue(mchorse.bbs_mod.recap.RecapScene.lentUseTimeLeft());
        }
    }
}
