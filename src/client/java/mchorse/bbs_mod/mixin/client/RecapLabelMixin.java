package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapDress;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityRenderer.class)
public class RecapLabelMixin
{
    @Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true)
    //? if >=1.21 {
    /*private void bbs$recapLabel(Entity entity, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light, float tickDelta, CallbackInfo info)
    *///?} else {
    private void bbs$recapLabel(Entity entity, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo info)
    //?}
    {
        if (RecapDress.isUnlabelled(entity))
        {
            info.cancel();
        }
    }
}
