package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapScene;
import net.minecraft.client.render.Camera;
import net.minecraft.client.sound.SoundExecutor;
import net.minecraft.client.sound.SoundListener;
import net.minecraft.client.sound.SoundListenerTransform;
import net.minecraft.client.sound.SoundSystem;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The world heard from a recorded entity, looking the camera's way, when Recap Studio asks for it. */
@Mixin(SoundSystem.class)
public class RecapListenerMixin
{
    @Shadow @Final
    private SoundListener listener;

    @Shadow @Final
    private SoundExecutor taskQueue;

    @Inject(method = "updateListenerPosition", at = @At("TAIL"))
    private void bbs$recapListener(Camera camera, CallbackInfo info)
    {
        Vec3d from = RecapScene.listenerPosition();

        if (from == null || !camera.isReady())
        {
            return;
        }

        SoundListenerTransform moved = new SoundListenerTransform(from, new Vec3d(camera.getHorizontalPlane()), new Vec3d(camera.getVerticalPlane()));

        this.taskQueue.execute(() -> this.listener.setTransform(moved));
    }
}
