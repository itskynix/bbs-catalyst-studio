package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.FilmChunks;
import mchorse.bbs_mod.utils.VideoRecorder;
import mchorse.bbs_mod.utils.iris.ShaderPackDirector;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

//? if >=1.21 {
/*@Mixin(RenderTickCounter.Dynamic.class)
public class RenderTickCounterMixin
{
    @Shadow
    private float tickDelta;

    @Shadow
    private float lastFrameDuration;

    @Shadow
    private long prevTimeMillis;

    private int heldFrames;

    private long lastFrameTime;

    @Inject(method = "beginRenderTick(JZ)I", at = @At("HEAD"), cancellable = true)
    public void onBeginRenderTick(long timeMillis, boolean tick, CallbackInfoReturnable<Integer> info)
    {
        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        if (videoRecorder.isRecording())
        {
            if (mchorse.bbs_mod.recap.RecapWorldOverlay.takeHold() | ShaderPackDirector.takeHold() | FilmChunks.takeHold())
            {
                BBSRendering.canRender = true;
                info.setReturnValue(0);

                return;
            }

            if (videoRecorder.getCounter() == 0)
            {
                this.tickDelta = 0;
            }

            if (this.heldFrames == 0)
            {
                if (BBSSettings.videoLimitFrameRate.get())
                {
                    long frameInterval = (long) (1000F / BBSRendering.getVideoFrameRate());

                    if (timeMillis - this.lastFrameTime < frameInterval)
                    {
                        BBSRendering.canRender = false;

                        info.setReturnValue(0);

                        return;
                    }

                    this.lastFrameTime = timeMillis;
                }

                this.lastFrameDuration = 20F / (float) BBSRendering.getVideoFrameRate();
                this.prevTimeMillis = timeMillis;
                this.tickDelta += this.lastFrameDuration;

                int i = (int) this.tickDelta;

                this.tickDelta -= (float) i;

                videoRecorder.serverTicks += i;
                BBSRendering.canRender = true;

                info.setReturnValue(i);
            }
            else
            {
                BBSRendering.canRender = false;

                info.setReturnValue(0);
            }

            this.heldFrames += 1;

            if (this.heldFrames >= BBSSettings.videoHeldFrames.get())
            {
                this.heldFrames = 0;
            }
        }
        else
        {
            this.heldFrames = 0;
            this.lastFrameTime = 0;
        }
    }
}
*///?} else {
@Mixin(RenderTickCounter.class)
public class RenderTickCounterMixin
{
    @Shadow
    public float tickDelta;

    @Shadow
    public float lastFrameDuration;

    @Shadow
    private long prevTimeMillis;

    private int heldFrames;

    private long lastFrameTime;

    @Inject(method = "beginRenderTick", at = @At("HEAD"), cancellable = true)
    public void onBeginRenderTick(long timeMillis, CallbackInfoReturnable<Integer> info)
    {
        VideoRecorder videoRecorder = BBSModClient.getVideoRecorder();

        if (videoRecorder.isRecording())
        {
            if (mchorse.bbs_mod.recap.RecapWorldOverlay.takeHold() | ShaderPackDirector.takeHold() | FilmChunks.takeHold())
            {
                BBSRendering.canRender = true;
                info.setReturnValue(0);

                return;
            }

            if (videoRecorder.getCounter() == 0)
            {
                this.tickDelta = 0;
            }

            if (this.heldFrames == 0)
            {
                if (BBSSettings.videoLimitFrameRate.get())
                {
                    long frameInterval = (long) (1000F / BBSRendering.getVideoFrameRate());

                    if (timeMillis - this.lastFrameTime < frameInterval)
                    {
                        BBSRendering.canRender = false;

                        info.setReturnValue(0);

                        return;
                    }

                    this.lastFrameTime = timeMillis;
                }

                this.lastFrameDuration = 20F / (float) BBSRendering.getVideoFrameRate();
                this.prevTimeMillis = timeMillis;
                this.tickDelta += this.lastFrameDuration;

                int i = (int) this.tickDelta;

                this.tickDelta -= (float) i;

                videoRecorder.serverTicks += i;
                BBSRendering.canRender = true;

                info.setReturnValue(i);
            }
            else
            {
                BBSRendering.canRender = false;

                info.setReturnValue(0);
            }

            this.heldFrames += 1;

            if (this.heldFrames >= BBSSettings.videoHeldFrames.get())
            {
                this.heldFrames = 0;
            }
        }
        else
        {
            this.heldFrames = 0;
            this.lastFrameTime = 0;
        }
    }
}
//?}
