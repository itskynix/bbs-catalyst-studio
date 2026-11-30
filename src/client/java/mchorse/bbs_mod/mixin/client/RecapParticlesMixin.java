package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapParticles;
import mchorse.bbs_mod.recap.RecapScene;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Recap Studio leaving the particles out of the world while hiding them, and tracking replayed ones for scrubbing. */
@Mixin(ParticleManager.class)
public class RecapParticlesMixin
{
    @Inject(method = "renderParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$recapHidesParticles(CallbackInfo info)
    {
        if (RecapScene.hidesParticles())
        {
            info.cancel();
        }
    }

    /* The visibility filter, by kind: what would be spawned of a hidden kind is not */

    @Inject(method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$recapFilterParticle(ParticleEffect effect, double x, double y, double z, double vx, double vy, double vz, CallbackInfoReturnable<Particle> info)
    {
        Identifier id = effect == null ? null : Registries.PARTICLE_TYPE.getId(effect.getType());

        if (id != null && RecapScene.hidesParticleType(id.toString()))
        {
            info.setReturnValue(null);
        }
    }

    @Inject(method = "addBlockBreakParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$recapFilterBreaking(CallbackInfo info)
    {
        if (RecapScene.hidesParticleType("minecraft:block"))
        {
            info.cancel();
        }
    }

    @Inject(method = "addBlockBreakingParticles", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$recapFilterHitting(CallbackInfo info)
    {
        if (RecapScene.hidesParticleType("minecraft:block"))
        {
            info.cancel();
        }
    }

    @Inject(method = "addParticle(Lnet/minecraft/client/particle/Particle;)V", at = @At("HEAD"), require = 0)
    private void bbs$recapTrackParticle(Particle particle, CallbackInfo info)
    {
        if (RecapParticles.replaying)
        {
            RecapParticles.trackSpawned(particle);
        }
    }
}
