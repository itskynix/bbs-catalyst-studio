package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.FilmChunks;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ClientWorld.class)
public class FilmChunksAmbientMixin
{
    @ModifyVariable(method = "doRandomBlockDisplayTicks", at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private int bbs$ambientX(int x)
    {
        return FilmChunks.isFollowing() ? FilmChunks.cameraBlock().getX() : x;
    }

    @ModifyVariable(method = "doRandomBlockDisplayTicks", at = @At("HEAD"), argsOnly = true, ordinal = 1, require = 0)
    private int bbs$ambientY(int y)
    {
        return FilmChunks.isFollowing() ? FilmChunks.cameraBlock().getY() : y;
    }

    @ModifyVariable(method = "doRandomBlockDisplayTicks", at = @At("HEAD"), argsOnly = true, ordinal = 2, require = 0)
    private int bbs$ambientZ(int z)
    {
        return FilmChunks.isFollowing() ? FilmChunks.cameraBlock().getZ() : z;
    }
}
