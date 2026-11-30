package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HeldItemRenderer.class)
public interface PovHeldItemRendererAccessor
{
    @Accessor("equipProgressMainHand")
    float bbs$getEquipProgressMainHand();

    @Accessor("equipProgressOffHand")
    float bbs$getEquipProgressOffHand();
}
