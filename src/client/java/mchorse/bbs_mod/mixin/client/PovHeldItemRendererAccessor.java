package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(HeldItemRenderer.class)
public interface PovHeldItemRendererAccessor
{
    @Accessor("equipProgressMainHand")
    float bbs$getEquipProgressMainHand();

    @Accessor("equipProgressOffHand")
    float bbs$getEquipProgressOffHand();

    @Invoker("renderFirstPersonMap")
    void bbs$renderFirstPersonMap(MatrixStack matrices, VertexConsumerProvider consumers, int light, ItemStack stack);
}
