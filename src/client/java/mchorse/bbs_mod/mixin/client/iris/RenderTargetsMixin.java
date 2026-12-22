package mchorse.bbs_mod.mixin.client.iris;

import net.irisshaders.iris.gl.texture.DepthBufferFormat;
import net.irisshaders.iris.shaderpack.properties.PackDirectives;
import net.irisshaders.iris.targets.RenderTargets;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RenderTargets.class, remap = false)
public class RenderTargetsMixin
{
    @Shadow
    private int currentDepthTexture;

    @Shadow
    private int cachedDepthBufferVersion;

    @Inject(method = "resizeIfNeeded", at = @At("HEAD"), remap = false)
    private void bbs$followSwappedDepth(int depthVersion, int depthTexture, int width, int height, DepthBufferFormat format, PackDirectives directives, CallbackInfoReturnable<Boolean> info)
    {
        if (depthTexture != this.currentDepthTexture)
        {
            this.cachedDepthBufferVersion = depthVersion - 1;
        }
    }
}
