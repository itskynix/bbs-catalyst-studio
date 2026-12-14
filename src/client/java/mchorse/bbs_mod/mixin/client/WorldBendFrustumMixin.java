package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.WorldBend;
import net.minecraft.client.render.Frustum;
import net.minecraft.util.math.Box;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Frustum.class)
public class WorldBendFrustumMixin
{
    @Inject(method = "isVisible(Lnet/minecraft/util/math/Box;)Z", at = @At("HEAD"), cancellable = true)
    private void bbs$keepBentBoxes(Box box, CallbackInfoReturnable<Boolean> info)
    {
        if (WorldBend.isActive())
        {
            info.setReturnValue(true);
        }
    }
}
