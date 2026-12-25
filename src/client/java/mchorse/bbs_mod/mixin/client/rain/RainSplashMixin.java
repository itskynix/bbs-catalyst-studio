package mchorse.bbs_mod.mixin.client.rain;

import mchorse.bbs_mod.client.RainShelters;
import mchorse.bbs_mod.client.WorldRain;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.particle.RainSplashParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BillboardParticle.class, priority = 1500)
public class RainSplashMixin
{
    @Inject(method = "buildGeometry", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$keepVehiclesDry(VertexConsumer consumer, Camera camera, float tickDelta, CallbackInfo info)
    {
        if ((Object) this instanceof RainSplashParticle && (WorldRain.isActive() || RainShelters.hides((BillboardParticle) (Object) this, camera, tickDelta)))
        {
            info.cancel();
        }
    }
}
