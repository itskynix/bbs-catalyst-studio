package mchorse.bbs_mod.mixin.client.rain;

import mchorse.bbs_mod.client.FilmRain;
import net.minecraft.client.particle.ParticleManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ParticleManager.class, priority = 1500)
public class SmartParticlesMixin
{
    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private void bbs$pausePlayerCulling(CallbackInfo info)
    {
        FilmRain.pausePlayerCulling();
    }

    @Inject(method = "tick", at = @At("TAIL"), require = 0)
    private void bbs$resumePlayerCulling(CallbackInfo info)
    {
        FilmRain.resumePlayerCulling();
    }
}
