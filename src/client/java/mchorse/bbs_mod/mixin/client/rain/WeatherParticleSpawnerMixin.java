package mchorse.bbs_mod.mixin.client.rain;

import mchorse.bbs_mod.client.FilmRain;
import mchorse.bbs_mod.client.WorldRain;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "pigcart.particlerain.WeatherParticleSpawner", remap = false)
public class WeatherParticleSpawnerMixin
{
    @Inject(method = "update", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void bbs$yieldToRainClip(CallbackInfo info)
    {
        if (WorldRain.isActive())
        {
            info.cancel();
        }
    }

    @Redirect(
        method = "update",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/util/math/BlockPos$Mutable;set(DDD)Lnet/minecraft/util/math/BlockPos$Mutable;",
            remap = true
        ),
        remap = false,
        require = 0
    )
    private static BlockPos.Mutable bbs$rainAroundCamera(BlockPos.Mutable pos, double x, double y, double z, ClientWorld world, Entity entity, float delta)
    {
        return FilmRain.place(pos, entity, x, y, z);
    }

    @Redirect(
        method = "spawnParticle",
        at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;prevY:D", remap = true),
        remap = false,
        require = 0
    )
    private static double bbs$rainSheetHeight(Entity entity)
    {
        return FilmRain.isActive() ? FilmRain.center().y : entity.prevY;
    }
}
