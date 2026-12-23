package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.VertexSorter;
import mchorse.bbs_mod.BBSModClient;
import org.joml.Matrix4f;
import mchorse.bbs_mod.camera.controller.CameraController;
import mchorse.bbs_mod.camera.controller.ICameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.IrisHandPass;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.eye.ActorEyeHands;
import mchorse.bbs_mod.client.PixelArt;
import mchorse.bbs_mod.items.GunZoom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.render.GameRenderer;
//? if >=1.21
/*import net.minecraft.client.render.RenderTickCounter;*/
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin
{
    @Unique
    private boolean bbs$tiltWorld;

    @Unique
    private float bbs$viewRoll;

    @Inject(method = "bobView", at = @At("HEAD"), cancellable = true)
    public void onBob(CallbackInfo ci)
    {
        if (BBSModClient.getCameraController().getCurrent() != null)
        {
            ci.cancel();
        }
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    public void onGetFov(CallbackInfoReturnable<Double> info)
    {
        GunZoom gunZoom = BBSModClient.getGunZoom();

        if (gunZoom != null)
        {
            info.setReturnValue((double) gunZoom.getFOV(info.getReturnValue().floatValue()));

            return;
        }

        CameraController controller = BBSModClient.getCameraController();

        if (controller.getCurrent() != null && !BBSRendering.isIrisShadowPass())
        {
            info.setReturnValue(IrisHandPass.isPass() ? ActorEyeHands.HAND_FOV : controller.getFOV());
        }
    }

    @Inject(method = "tiltViewWhenHurt", at = @At("HEAD"), cancellable = true)
    public void onTiltViewWhenHurt(MatrixStack matrices, float tickDelta, CallbackInfo info)
    {
        CameraController controller = BBSModClient.getCameraController();

        if (controller.getCurrent() != null && !BBSRendering.isIrisShadowPass())
        {
            this.bbs$viewRoll = controller.getRoll();
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.bbs$viewRoll));

            mchorse.bbs_mod.film.eye.PovActions.applyNausea(matrices);

            info.cancel();
        }
        else if (this.bbs$tiltWorld)
        {
            this.bbs$viewRoll = SeatSession.getViewRoll(tickDelta);

            if (this.bbs$viewRoll != 0F)
            {
                matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(this.bbs$viewRoll));
            }
        }

        this.bbs$tiltWorld = false;
    }

    //? if >=1.21 {
    /*@Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    public void onRenderHand(net.minecraft.client.render.Camera camera, float tickDelta, Matrix4f positionMatrix, CallbackInfo info)
    *///?} else {
    @Inject(method = "renderHand", at = @At("HEAD"), cancellable = true)
    public void onRenderHand(MatrixStack matrices, net.minecraft.client.render.Camera camera, float tickDelta, CallbackInfo info)
    //?}
    {
        if (mchorse.bbs_mod.recap.RecapScene.renderPovHands(camera, tickDelta))
        {
            info.cancel();

            return;
        }

        if (ActorEyeHands.render(camera, tickDelta))
        {
            info.cancel();

            return;
        }

        ICameraController current = BBSModClient.getCameraController().getCurrent();

        if (current instanceof PlayCameraController)
        {
            info.cancel();
        }
    }

    @Inject(method = "showFloatingItem", at = @At("HEAD"))
    private void bbs$recordFloatingItem(net.minecraft.item.ItemStack floatingItem, CallbackInfo info)
    {
        mchorse.bbs_mod.recap.RecapRecorder.onTotem(floatingItem);

        mchorse.bbs_mod.film.Recorder recorder = BBSModClient.getFilms() == null ? null : BBSModClient.getFilms().getRecorder();

        if (recorder != null && !recorder.hasNotStarted() && recorder.tick >= 0)
        {
            recorder.pov.recordTotem(floatingItem, recorder.tick);
        }
    }

    @Inject(method = "render", at = @At("HEAD"))
    private void bbs$beginPovFrame(/*$ hudp*/float tickDelta, long startTime, boolean tick/**/, CallbackInfo info)
    {
        mchorse.bbs_mod.film.eye.ActorEyeState.beginFrame();
    }

    @Inject(at = @At("HEAD"), method = "renderWorld")
    private void onWorldRenderBegin(CallbackInfo callbackInfo)
    {
        this.bbs$tiltWorld = true;
        this.bbs$viewRoll = 0F;

        BBSRendering.onWorldRenderBegin();
    }

    @Inject(method = "getRenderTypeTextProgram", at = @At("HEAD"), cancellable = true)
    private static void onGetRenderTypeTextProgram(CallbackInfoReturnable<ShaderProgram> info)
    {
        ShaderProgram program = PixelArt.getTextProgram(false);

        if (program != null)
        {
            info.setReturnValue(program);
        }
    }

    @Inject(method = "getRenderTypeTextIntensityProgram", at = @At("HEAD"), cancellable = true)
    private static void onGetRenderTypeTextIntensityProgram(CallbackInfoReturnable<ShaderProgram> info)
    {
        ShaderProgram program = PixelArt.getTextProgram(true);

        if (program != null)
        {
            info.setReturnValue(program);
        }
    }

    //? if >=1.21 {
    /*@ModifyArg(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;setupFrustum(Lnet/minecraft/util/math/Vec3d;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"
        ),
        index = 2
    )
    *///?} else {
    @ModifyArg(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;setupFrustum(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/util/math/Vec3d;Lorg/joml/Matrix4f;)V"
        ),
        index = 2
    )
    //?}
    private Matrix4f onSetupFrustumProjection(Matrix4f projection)
    {
        Matrix4f frustum = BBSRendering.getOrthoProjection((GameRenderer) (Object) this, projection, 20F);

        if (this.bbs$viewRoll == 0F || BBSRendering.isIrisShadersEnabled())
        {
            return frustum;
        }

        return new Matrix4f(frustum).rotateZ((float) Math.toRadians(this.bbs$viewRoll));
    }

    //? if >=1.21 {
    /*@ModifyArg(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/render/RenderTickCounter;ZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lnet/minecraft/client/render/LightmapTextureManager;Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;)V"
        ),
        index = 6
    )
    *///?} else {
    @ModifyArg(
        method = "renderWorld",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/render/WorldRenderer;render(Lnet/minecraft/client/util/math/MatrixStack;FJZLnet/minecraft/client/render/Camera;Lnet/minecraft/client/render/GameRenderer;Lnet/minecraft/client/render/LightmapTextureManager;Lorg/joml/Matrix4f;)V"
        ),
        index = 7
    )
    //?}
    private Matrix4f onRenderProjection(Matrix4f projection)
    {
        Matrix4f ortho = BBSRendering.getOrthoProjection((GameRenderer) (Object) this, projection, 0F);

        if (ortho != projection)
        {
            RenderSystem.setProjectionMatrix(ortho, VertexSorter.BY_Z);
        }

        return ortho;
    }

    @Inject(at = @At("RETURN"), method = "renderWorld")
    private void onWorldRenderEnd(CallbackInfo callbackInfo)
    {
        BBSRendering.onWorldRenderEnd();
    }

    @Inject(method = "render", at = @At(value = "FIELD", target = "Lnet/minecraft/client/option/GameOptions;hudHidden:Z", opcode = Opcodes.GETFIELD, ordinal = 0))
    private void onBeforeHudRendering(/*$ hudp*/float tickDelta, long startTime, boolean tick/**/, CallbackInfo info)
    {
        if (MinecraftClient.getInstance().options.hudHidden)
        {
            BBSRendering.onRenderBeforeScreen();
        }
    }
}