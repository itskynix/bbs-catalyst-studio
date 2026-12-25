package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerEntity.class)
public class VehicleRideBlocksMixin
{
    @Inject(method = "pushOutOfBlocks", at = @At("HEAD"), cancellable = true)
    public void onPushOutOfBlocks(double x, double z, CallbackInfo info)
    {
        if (VehicleRide.isSeated((ClientPlayerEntity) (Object) this) || SeatSession.isResting((ClientPlayerEntity) (Object) this) || ClimbSession.isClimbing((ClientPlayerEntity) (Object) this))
        {
            info.cancel();
        }
    }
}
