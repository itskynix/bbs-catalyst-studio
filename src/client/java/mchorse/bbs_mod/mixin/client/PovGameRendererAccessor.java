package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface PovGameRendererAccessor
{
    @Accessor("fovMultiplier")
    float bbs$getFovMultiplier();

    @Invoker("getFov")
    double bbs$getFov(Camera camera, float tickDelta, boolean changingFov);
}
