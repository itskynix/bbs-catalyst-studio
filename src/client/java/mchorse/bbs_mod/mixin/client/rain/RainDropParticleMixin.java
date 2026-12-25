package mchorse.bbs_mod.mixin.client.rain;

import mchorse.bbs_mod.client.RainShelters;
import mchorse.bbs_mod.client.WorldRain;
import net.minecraft.client.particle.BillboardParticle;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "pigcart.particlerain.particle.RainDropParticle", remap = false)
public class RainDropParticleMixin
{
    @Inject(method = {"method_3074", "buildGeometry"}, at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void bbs$keepVehiclesDry(VertexConsumer consumer, Camera camera, float tickDelta, CallbackInfo info)
    {
        if (WorldRain.isActive() || RainShelters.hides((BillboardParticle) (Object) this, camera, tickDelta))
        {
            info.cancel();
        }
    }
}
