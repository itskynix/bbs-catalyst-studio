package mchorse.bbs_mod.mixin.client.iris;

import mchorse.bbs_mod.client.IrisHandPass;
import mchorse.bbs_mod.client.WorldBend;
import mchorse.bbs_mod.film.eye.ActorEyeHands;
import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.irisshaders.iris.pathways.HandRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(HandRenderer.class)
public class HandRendererMixin
{
    @Inject(method = "isActive", at = @At("HEAD"), cancellable = true, remap = false)
    private void onIsActive(CallbackInfoReturnable<Boolean> info)
    {
        if (IrisUtils.isRenderingOffscreen())
        {
            info.setReturnValue(false);
        }
    }

    @Inject(method = "canRender", at = @At("HEAD"), cancellable = true, remap = false)
    private void bbs$actorEyeHands(Camera camera, GameRenderer gameRenderer, CallbackInfoReturnable<Boolean> info)
    {
        if (RecapScene.wantsPovHands() || ActorEyeHands.wantsHands(camera))
        {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "renderSolid", at = @At("HEAD"), remap = false)
    private void bbs$beginSolidHands(CallbackInfo info)
    {
        WorldBend.pause();
        IrisHandPass.begin(false);
    }

    @Inject(method = "renderTranslucent", at = @At("HEAD"), remap = false)
    private void bbs$beginTranslucentHands(CallbackInfo info)
    {
        WorldBend.pause();
        IrisHandPass.begin(true);
    }

    @Inject(method = {"renderSolid", "renderTranslucent"}, at = @At("RETURN"), remap = false)
    private void bbs$endHands(CallbackInfo info)
    {
        IrisHandPass.end();
        WorldBend.resume();
    }
}
