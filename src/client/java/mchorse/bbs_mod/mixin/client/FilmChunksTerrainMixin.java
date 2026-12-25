package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mchorse.bbs_mod.client.FilmChunks;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = WorldRenderer.class, priority = 1500)
public class FilmChunksTerrainMixin
{
    @ModifyExpressionValue(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getX()D"), require = 0)
    private double bbs$terrainX(double original, @Local(argsOnly = true) Camera camera)
    {
        return FilmChunks.isFollowing() ? camera.getPos().x : original;
    }

    @ModifyExpressionValue(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getY()D"), require = 0)
    private double bbs$terrainY(double original, @Local(argsOnly = true) Camera camera)
    {
        return FilmChunks.isFollowing() ? camera.getPos().y : original;
    }

    @ModifyExpressionValue(method = "setupTerrain", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;getZ()D"), require = 0)
    private double bbs$terrainZ(double original, @Local(argsOnly = true) Camera camera)
    {
        return FilmChunks.isFollowing() ? camera.getPos().z : original;
    }
}
