package mchorse.bbs_mod.mixin.client.mtr;

import mchorse.bbs.compat.mtr.MtrGovernor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "org.mtr.mod.data.VehicleExtension", remap = false)
public abstract class VehicleExtensionMixin
{
    @Inject(
        method = "simulate(J)V",
        at = @At(
            value = "INVOKE",
            target = "Lorg/mtr/mod/data/PersistentVehicleData;tick(DJLorg/mtr/core/data/VehicleExtraData;)V",
            shift = At.Shift.AFTER,
            remap = false
        ),
        remap = false,
        require = 0
    )
    private void bbs$enforceGovernedState(long millisElapsed, CallbackInfo info)
    {
        MtrGovernor.enforce(this);
    }
}
