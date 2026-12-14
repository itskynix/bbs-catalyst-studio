package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.client.IrisHandPass;
import mchorse.bbs_mod.film.eye.ActorEyeHands;
import mchorse.bbs_mod.recap.RecapScene;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class PovIrisHandsMixin
{
    @Inject(method = "renderItem(FLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider$Immediate;Lnet/minecraft/client/network/ClientPlayerEntity;I)V", at = @At("HEAD"), cancellable = true)
    private void bbs$irisActorEyeHands(float tickDelta, MatrixStack matrices, VertexConsumerProvider.Immediate consumers, ClientPlayerEntity player, int light, CallbackInfo info)
    {
        if (!IrisHandPass.isActive())
        {
            return;
        }

        if (RecapScene.renderPovHandsIris(tickDelta) || ActorEyeHands.renderIris(tickDelta))
        {
            info.cancel();
        }
    }
}
