package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GameRenderer.class)
public interface PovGameRendererAccessor
{
    @Accessor("fovMultiplier")
    float bbs$getFovMultiplier();
}
