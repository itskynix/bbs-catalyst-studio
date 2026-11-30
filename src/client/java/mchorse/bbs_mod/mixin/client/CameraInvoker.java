package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.render.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public interface CameraInvoker
{
    @Invoker("setPos")
    public void bbs$setPos(double x, double y, double z);

    @Invoker("setRotation")
    public void bbs$setRotation(float yaw, float pitch);
}
