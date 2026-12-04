package mchorse.bbs_mod.mixin.client.sodium;

import mchorse.bbs_mod.camera.clips.misc.ThirdPersonFade;
//? if >=1.21 {
/*import net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.util.math.BlockPos;
*///?} else {
import me.jellysquid.mods.sodium.client.render.chunk.compile.ChunkBuildBuffers;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderContext;
import me.jellysquid.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer;
//?}
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = BlockRenderer.class, remap = false)
public class ThirdPersonFadeSodiumMixin
{
    //? if >=1.21 {
    /*@Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbs$fadeThin(BakedModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci)
    {
        if (ThirdPersonFade.isHidden(pos))
        {
            ci.cancel();
        }
    }
    *///?} else {
    @Inject(method = "renderModel", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbs$fadeThin(BlockRenderContext ctx, ChunkBuildBuffers buffers, CallbackInfo ci)
    {
        if (ThirdPersonFade.isHidden(ctx.pos()))
        {
            ci.cancel();
        }
    }
    //?}
}
