package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.PushSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.selectors.ISelectorOwnerProvider;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public class LivingEntityUpdateMixin
{
    @Inject(method = "baseTick", at = @At("TAIL"))
    public void onBaseTick(CallbackInfo info)
    {
        ((ISelectorOwnerProvider) this).getOwner().update();
    }

    @Inject(method = "turnHead", at = @At("HEAD"), cancellable = true)
    public void onTurnHead(float bodyRotation, float headRotation, CallbackInfoReturnable<Float> info)
    {
        if (SeatSession.holdsBody((LivingEntity) (Object) this) || ClimbSession.holdsBody((LivingEntity) (Object) this) || PushSession.holdsBody((LivingEntity) (Object) this))
        {
            info.setReturnValue(headRotation);
        }
    }
}