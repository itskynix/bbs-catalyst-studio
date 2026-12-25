package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.minecraft.server.network.ServerPlayNetworkHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.world.WorldView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayNetworkHandler.class)
public class VehicleRideMoveMixin
{
    @Shadow
    public ServerPlayerEntity player;

    @Inject(method = "isPlayerNotCollidingWithBlocks", at = @At("HEAD"), cancellable = true)
    private void bbs$seatedInVehicle(WorldView world, Box box, double newX, double newY, double newZ, CallbackInfoReturnable<Boolean> cir)
    {
        if (VehicleRide.isSeatedAnywhere(this.player) || SeatSession.isResting(this.player) || ClimbSession.isClimbing(this.player))
        {
            cir.setReturnValue(false);
        }
    }
}
