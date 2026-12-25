package mchorse.bbs_mod.mixin.client;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.WorldBend;
import mchorse.bbs_mod.client.WorldRain;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.forms.FormTranslucentQueue;
import mchorse.bbs_mod.forms.renderers.utils.FramebufferDebug;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
//? if >=1.21
/*import net.minecraft.client.render.RenderTickCounter;*/
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public class WorldRendererMixin
{
    @Shadow
    public Framebuffer entityOutlinesFramebuffer;

    @Inject(method = "render", at = @At("HEAD"))
    public void onRenderWorldStart(CallbackInfo info)
    {
        FormTranslucentQueue.begin();
        FormPortals.beginFrame();
        FramebufferDebug.newFrame();
    }

    //? if >=1.21 {
    /*@Inject(method = "render", at = @At("HEAD"))
    private void bbs$beginWorldBend(RenderTickCounter tickCounter, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightmapTextureManager lightmap, Matrix4f view, Matrix4f projection, CallbackInfo info)
    {
        WorldBend.begin(BBSRendering.findWorldBend(), camera, view, projection);
    }
    *///?} else {
    @Inject(method = "render", at = @At("HEAD"))
    private void bbs$beginWorldBend(MatrixStack matrices, float tickDelta, long limitTime, boolean renderBlockOutline, Camera camera, GameRenderer gameRenderer, LightmapTextureManager lightmap, Matrix4f projection, CallbackInfo info)
    {
        WorldBend.begin(BBSRendering.findWorldBend(), camera, matrices.peek().getPositionMatrix(), projection);
    }
    //?}

    @Inject(method = "render", at = @At("RETURN"))
    public void onRenderWorldEnd(CallbackInfo info)
    {
        FormTranslucentQueue.flush();
        WorldBend.end();
    }

    //? if >=1.21
    /*@ModifyConstant(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", constant = @Constant(floatValue = -90F))*/
    //? if <1.21
    @ModifyConstant(method = "renderSky(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", constant = @Constant(floatValue = -90F))
    private float rotateSunHorizontally(float rotation)
    {
        return rotation + BBSRendering.getSunHorizontalRotation();
    }

    //? if >=1.21
    /*@Inject(method = "renderSky(Lorg/joml/Matrix4f;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)*/
    //? if <1.21
    @Inject(method = "renderSky(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FLnet/minecraft/client/render/Camera;ZLjava/lang/Runnable;)V", at = @At("HEAD"), cancellable = true)
    public void onRenderSky(CallbackInfo info)
    {
        if (mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.isActive())
        {
            float r = mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.red();
            float g = mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.green();
            float b = mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.blue();

            GL11.glClearColor(r, g, b, 1F);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            RenderSystem.setShaderFogColor(r, g, b, 1F);

            info.cancel();

            return;
        }

        if (mchorse.bbs_mod.recap.RecapScene.hidesSky())
        {
            GL11.glClearColor(BBSRendering.getFogRed(), BBSRendering.getFogGreen(), BBSRendering.getFogBlue(), 1F);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

            info.cancel();

            return;
        }

        if (BBSRendering.isChromaSky())
        {
            Color color = Color.rgba(BBSRendering.getChromaArgb());

            GL11.glClearColor(color.r, color.g, color.b, 1F);
            GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
            RenderSystem.setShaderFogColor(color.r, color.g, color.b, 1F);

            info.cancel();

            return;
        }

        if (mchorse.bbs_mod.film.eye.PovActions.fog() != null)
        {
            info.cancel();
        }
    }

    //? if <1.21 {
    @Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;Lorg/joml/Matrix4f;FDDD)V", at = @At("HEAD"), cancellable = true)
    public void onRenderClouds(CallbackInfo info)
    {
        if (BBSRendering.isGreenScreen() || mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.isActive() || mchorse.bbs_mod.recap.RecapScene.hidesSky())
        {
            info.cancel();
        }
    }

    @Inject(method = "renderWeather(Lnet/minecraft/client/render/LightmapTextureManager;FDDD)V", at = @At("HEAD"), cancellable = true)
    public void onRenderWeather(CallbackInfo info)
    {
        if (WorldRain.isActive() || BBSRendering.isGreenScreen() || mchorse.bbs_mod.forms.renderers.utils.FakeSpaceSky.isActive())
        {
            info.cancel();
        }
    }
    //?}

    //? if >=1.21 {
    /*@Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true)
    public void onRenderLayer(RenderLayer renderLayer, double cameraX, double cameraY, double cameraZ, Matrix4f viewMatrix, Matrix4f positionMatrix, CallbackInfo info)
    {
        MatrixStack matrices = new MatrixStack();

        matrices.peek().getPositionMatrix().set(viewMatrix);
    *///?} else {
    @Inject(method = "renderLayer", at = @At("HEAD"), cancellable = true)
    public void onRenderLayer(RenderLayer renderLayer, MatrixStack matrices, double cameraX, double cameraY, double cameraZ, Matrix4f positionMatrix, CallbackInfo info)
    {
    //?}
        /* Iris' shadow pass re-runs renderLayer into the shadow map early in the frame — its
         * translucent layer must not fire the flush, or the queue deactivates before the main
         * pass has even rendered the forms. */
        if (renderLayer == RenderLayer.getTranslucent() && !BBSRendering.isIrisShadowPass())
        {
            FormTranslucentQueue.flush();
        }

        if (BBSRendering.isChromaHidingTerrain())
        {
            BBSRendering.onRenderChunkLayer(matrices);

            info.cancel();
        }
    }

    //? if >=1.21 {
    /*@Inject(method = "renderLayer", at = @At("TAIL"))
    public void onRenderChunkLayer(RenderLayer layer, double x, double y, double z, Matrix4f viewMatrix, Matrix4f positionMatrix, CallbackInfo info)
    {
        if (layer == RenderLayer.getSolid())
        {
            MatrixStack stack = new MatrixStack();

            stack.peek().getPositionMatrix().set(viewMatrix);

            BBSRendering.onRenderChunkLayer(stack);
        }
    }
    *///?} else {
    @Inject(method = "renderLayer", at = @At("TAIL"))
    public void onRenderChunkLayer(RenderLayer layer, MatrixStack stack, double x, double y, double z, Matrix4f positionMatrix, CallbackInfo info)
    {
        if (layer == RenderLayer.getSolid())
        {
            BBSRendering.onRenderChunkLayer(stack);
        }
    }
    //?}

    /** Recap Studio leaving out the entities or the players a recap hides, with their shadows and names. */
    @Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true, require = 0)
    private void bbs$recapHidesEntity(net.minecraft.entity.Entity entity, double cameraX, double cameraY, double cameraZ, float tickDelta, MatrixStack matrices, net.minecraft.client.render.VertexConsumerProvider vertexConsumers, CallbackInfo info)
    {
        if (mchorse.bbs_mod.recap.RecapScene.hides(entity))
        {
            info.cancel();
        }
    }

    @Inject(at = @At("RETURN"), method = "loadEntityOutlinePostProcessor")
    private void onLoadEntityOutlineShader(CallbackInfo info)
    {
        BBSRendering.resizeExtraFramebuffers();
    }

    @Inject(at = @At("RETURN"), method = "onResized")
    private void onResized(CallbackInfo info)
    {
        if (this.entityOutlinesFramebuffer == null)
        {
            return;
        }

        BBSRendering.resizeExtraFramebuffers();
    }
}
