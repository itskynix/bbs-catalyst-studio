package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.eye.LiveHands;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HeldItemRenderer.class)
public class LiveHandsMixin
{
    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), cancellable = true)
    private void bbs$reachingHands(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo info)
    {
        if (LiveHands.render(player, tickDelta, hand, swingProgress, item, equipProgress, matrices, consumers, light))
        {
            info.cancel();
        }
    }

    @ModifyVariable(method = "renderFirstPersonItem", at = @At("HEAD"), argsOnly = true, ordinal = 3)
    private float bbs$lowerItem(float equipProgress, AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress, ItemStack item)
    {
        return equipProgress + LiveHands.lowered(player, tickDelta, hand, item);
    }
}
