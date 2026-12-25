package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class VehicleRidePushMixin
{
    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true)
    public void onPushAwayFrom(Entity entity, CallbackInfo info)
    {
        if (VehicleRide.isSeatedAnywhere((Entity) (Object) this) || VehicleRide.isSeatedAnywhere(entity)
            || SeatSession.isResting((Entity) (Object) this) || SeatSession.isResting(entity)
            || ClimbSession.isClimbing((Entity) (Object) this) || ClimbSession.isClimbing(entity))
        {
            info.cancel();
        }
    }
}
