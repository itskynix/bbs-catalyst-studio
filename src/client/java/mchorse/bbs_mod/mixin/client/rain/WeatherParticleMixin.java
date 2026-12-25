package mchorse.bbs_mod.mixin.client.rain;

import mchorse.bbs_mod.client.FilmRain;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "pigcart.particlerain.particle.WeatherParticle", remap = false)
public class WeatherParticleMixin
{
    @Redirect(
        method = "removeIfOOB",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;squaredDistanceTo(DDD)D", remap = true),
        remap = false,
        require = 0
    )
    private double bbs$distanceToCamera(Entity entity, double x, double y, double z)
    {
        return FilmRain.isActive() ? FilmRain.center().squaredDistanceTo(x, y, z) : entity.squaredDistanceTo(x, y, z);
    }
}
