package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.particles.vanilla.VanillaParticleScene;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.render.LightmapTextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Particle.class)
public class ParticleMixin
{
    @Inject(method = "getBrightness", at = @At("HEAD"), cancellable = true)
    private void bbs$fullBrightInPreview(float tint, CallbackInfoReturnable<Integer> cir)
    {
        if (VanillaParticleScene.isRendering())
        {
            cir.setReturnValue(LightmapTextureManager.MAX_LIGHT_COORDINATE);
        }
    }
}
