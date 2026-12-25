package mchorse.bbs_mod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.blocks.entities.ModelBlockEntity;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.fx.ScreenShaderGraphClip;
import mchorse.bbs_mod.camera.clips.misc.CurveClip;
import mchorse.bbs_mod.camera.controller.CameraWorkCameraController;
import mchorse.bbs_mod.camera.controller.PlayCameraController;
import mchorse.bbs_mod.api.events.ModelBlockEntityUpdateCallback;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.WorldFilmController;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import mchorse.bbs_mod.forms.FormRenderLast;
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexConsumer;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureFormat;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.FrameOverlays;
import mchorse.bbs_mod.ui.film.PostFxRenderer;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.cubic.model.ModelSetupQueue;
import mchorse.bbs_mod.forms.renderers.utils.RenderFrame;
import mchorse.bbs_mod.ui.utils.Gizmo;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.iris.IrisUtils;
import mchorse.bbs_mod.utils.iris.ShaderCurves;
import mchorse.bbs_mod.utils.iris.ShaderPackDirector;
import mchorse.bbs_mod.utils.sodium.SodiumUtils;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.impl.client.rendering.WorldRenderContextImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.irisshaders.iris.uniforms.custom.cached.CachedUniform;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.WindowFramebuffer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import java.io.File;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.IntSupplier;
import net.minecraft.client.gl.PostEffectPass;
import net.minecraft.client.gl.PostEffectProcessor;
import mchorse.bbs_mod.mixin.client.PostEffectPassAccessor;
import mchorse.bbs_mod.mixin.client.PostEffectProcessorAccessor;
import mchorse.bbs_mod.mixin.client.WorldRendererAccessor;

public class BBSRendering
{
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final Set<ModelBlockEntity> capturedModelBlocks = new HashSet<>();

    public static boolean canRender;

    public static boolean renderingWorld;
    public static int lastAction;

    private static boolean customSize;
    private static boolean iris;
    private static boolean sodium;
    private static boolean optifine;

    private static int width;
    private static int height;

    private static float orthoDistance = -1F;

    private static boolean toggleFramebuffer;
    private static boolean frameCapturedThisRender;
    private static Framebuffer framebuffer;
    private static Framebuffer clientFramebuffer;
    private static Texture texture;
    private static mchorse.bbs_mod.graphics.Framebuffer exportFramebuffer;

    private static float fogRed = 0.5F;
    private static float fogGreen = 0.7F;
    private static float fogBlue = 1.0F;

    public static void setFogColor(float r, float g, float b)
    {
        fogRed = r;
        fogGreen = g;
        fogBlue = b;
    }

    public static float getFogRed()
    {
        return fogRed;
    }

    public static float getFogGreen()
    {
        return fogGreen;
    }

    public static float getFogBlue()
    {
        return fogBlue;
    }

    private static Runnable pendingExportResolutionAction;

    public static int getMotionBlur()
    {
        return getMotionBlur(BBSSettings.videoFrameRate.get(), getMotionBlurFactor());
    }

    public static int getMotionBlur(double fps, int target)
    {
        int i = 0;

        while (fps < target)
        {
            fps *= 2;

            i++;
        }

        return i;
    }

    public static int getMotionBlurFactor()
    {
        return getMotionBlurFactor(BBSSettings.videoMotionBlur.get());
    }

    public static int getMotionBlurFactor(int integer)
    {
        return integer == 0 ? 0 : (int) Math.pow(2, 6 + integer);
    }

    public static int getVideoWidth()
    {
        return width == 0 ? BBSSettings.videoWidth.get() : width;
    }

    public static int getVideoHeight()
    {
        return height == 0 ? BBSSettings.videoHeight.get() : height;
    }

    public static int getVideoFrameRate()
    {
        int frameRate = BBSSettings.videoFrameRate.get();

        return frameRate * (1 << getMotionBlur(frameRate, getMotionBlurFactor()));
    }

    public static File getVideoFolder()
    {
        File custom = resolveVideoFolder(BBSSettings.videoExportPath.get());

        if (custom != null && prepareFolder(custom))
        {
            return custom;
        }

        File defaultExportDir = getDefaultVideoFolder();

        defaultExportDir.mkdirs();

        return defaultExportDir;
    }

    public static File getDefaultVideoFolder()
    {
        return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("bbs_videos").toFile();
    }

    public static File resolveVideoFolder(String path)
    {
        if (path == null)
        {
            return null;
        }

        String trimmed = path.replace("\"", "").trim();

        return trimmed.isEmpty() ? null : new File(trimmed);
    }

    public static boolean isVideoFolderUsable(String path)
    {
        File folder = resolveVideoFolder(path);

        return folder == null || prepareFolder(folder);
    }

    private static boolean prepareFolder(File folder)
    {
        if (folder.isDirectory())
        {
            return true;
        }

        if (folder.exists())
        {
            return false;
        }

        try
        {
            return folder.mkdirs() || folder.isDirectory();
        }
        catch (SecurityException e)
        {
            return false;
        }
    }

    public static boolean canReplaceFramebuffer()
    {
        return customSize && (renderingWorld || (toggleFramebuffer && UIScreen.getCurrentMenu() == null));
    }

    public static boolean isCustomSize()
    {
        return customSize;
    }

    public static void setCustomSize(boolean customSize)
    {
        setCustomSize(customSize, 0, 0);
    }

    public static void setCustomSize(boolean customSize, int w, int h)
    {
        if (customSize && (w <= 0 || h <= 0))
        {
            MinecraftClient mc = MinecraftClient.getInstance();
            Window window = mc != null ? mc.getWindow() : null;

            if (window != null && window.getFramebufferWidth() > 0 && window.getFramebufferHeight() > 0)
            {
                w = window.getFramebufferWidth();
                h = window.getFramebufferHeight();
            }
            else
            {
                w = Math.max(2, BBSSettings.videoWidth.get());
                h = Math.max(2, BBSSettings.videoHeight.get());
            }
        }

        int newWidth = !customSize ? 0 : w;
        int newHeight = !customSize ? 0 : h;

        if (BBSRendering.customSize == customSize && width == newWidth && height == newHeight)
        {
            return;
        }

        LOGGER.info("[BBS film] setCustomSize customSize={} w={} h={} (stored width/height will be {})",
            customSize, w, h, customSize ? w + "/" + h : "0/0");
        BBSRendering.customSize = customSize;

        width = newWidth;
        height = newHeight;

        if (!customSize)
        {
            updateFabulousTransparency(false);
            resizeExtraFramebuffers();
        }
    }

    public static Texture getTexture()
    {
        if (texture == null)
        {
            texture = new Texture();
            texture.setFormat(TextureFormat.RGBA_U8);
            texture.setFilter(GL11.GL_NEAREST);
        }

        return texture;
    }

    public static void startTick()
    {
        capturedModelBlocks.clear();
    }

    public static void setup()
    {
        iris = FabricLoader.getInstance().isModLoaded("iris");
        sodium = FabricLoader.getInstance().isModLoaded("sodium");
        optifine = FabricLoader.getInstance().isModLoaded("optifabric");

        ModelBlockEntityUpdateCallback.EVENT.register((entity) ->
        {
            if (entity.getWorld().isClient())
            {
                capturedModelBlocks.add(entity);
            }
        });

        if (!iris)
        {
            return;
        }

        try
        {
            IrisUtils.setup();
        }
        catch (Throwable t)
        {
            iris = false;
            System.err.println("[BBS] Iris PBR integration unavailable, continuing without it: " + t);
        }
    }

    public static Framebuffer getFramebuffer()
    {
        return framebuffer;
    }

    public static void setupFramebuffer()
    {
        Window window = MinecraftClient.getInstance().getWindow();

        framebuffer = new WindowFramebuffer(window.getFramebufferWidth(), window.getFramebufferHeight());
    }

    public static void resizeExtraFramebuffers()
    {
        Set<Framebuffer> buffers = new HashSet<>();
        MinecraftClient mc = MinecraftClient.getInstance();

        buffers.add(mc.worldRenderer.getEntityOutlinesFramebuffer());
        buffers.add(mc.worldRenderer.getTranslucentFramebuffer());
        buffers.add(mc.worldRenderer.getEntityFramebuffer());
        buffers.add(mc.worldRenderer.getParticlesFramebuffer());
        buffers.add(mc.worldRenderer.getWeatherFramebuffer());
        buffers.add(mc.worldRenderer.getCloudsFramebuffer());

        for (Framebuffer buffer : buffers)
        {
            resizeFramebuffer(buffer);
        }
    }

    public static void resizeFramebuffer(Framebuffer framebuffer)
    {
        if (framebuffer == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        int w = Math.max(1, mc.getWindow().getFramebufferWidth());
        int h = Math.max(1, mc.getWindow().getFramebufferHeight());

        if (customSize && width > 0 && height > 0)
        {
            w = width;
            h = height;
        }

        if (framebuffer.textureWidth == w && framebuffer.textureHeight == h)
        {
            return;
        }

        framebuffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void resizeFramebuffer(int w, int h)
    {
        if (framebuffer == null)
        {
            return;
        }

        w = Math.max(1, w);
        h = Math.max(1, h);

        if (framebuffer.textureWidth == w && framebuffer.textureHeight == h)
        {
            return;
        }

        framebuffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
    }

    public static void toggleFramebuffer(boolean toggleFramebuffer)
    {
        if (toggleFramebuffer == BBSRendering.toggleFramebuffer)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        Window window = mc.getWindow();

        BBSRendering.toggleFramebuffer = toggleFramebuffer;

        if (toggleFramebuffer)
        {
            int w = Math.max(1, mc.getWindow().getFramebufferWidth());
            int h = Math.max(1, mc.getWindow().getFramebufferHeight());

            if (customSize && width > 0 && height > 0)
            {
                w = width;
                h = height;
            }

            resizeExtraFramebuffers();

            if (framebuffer == null)
            {
                setupFramebuffer();
            }

            if (framebuffer.textureWidth != w || framebuffer.textureHeight != h)
            {
                framebuffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
            }

            clientFramebuffer = mc.getFramebuffer();

            reassignFramebuffer(framebuffer);

            updateFabulousTransparency(true);

            framebuffer.beginWrite(true);

            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);

            float r;
            float g;
            float b;

            if (BBSRendering.isChromaSky())
            {
                Color color = Color.rgba(BBSRendering.getChromaArgb());

                r = color.r;
                g = color.g;
                b = color.b;
            }
            else
            {
                r = fogRed;
                g = fogGreen;
                b = fogBlue;
            }

            framebuffer.setClearColor(r, g, b, 1F);
            RenderSystem.clearColor(r, g, b, 1F);
            framebuffer.clear(MinecraftClient.IS_SYSTEM_MAC);

            framebuffer.beginWrite(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        }
        else
        {
            int drawW = window.getFramebufferWidth();
            int drawH = window.getFramebufferHeight();
            reassignFramebuffer(clientFramebuffer);

            if (!customSize)
            {
                updateFabulousTransparency(false);
            }

            mc.getFramebuffer().beginWrite(true);

            if (width != 0)
            {
                UIBaseMenu currentMenu = UIScreen.getCurrentMenu();
                boolean filmPanelShowing = currentMenu instanceof UIDashboard dashboard
                    && (dashboard.getPanels().panel instanceof UIFilmPanel
                        || dashboard.getPanels().panel instanceof mchorse.bbs_mod.ui.dashboard.panels.UICatalystPanel);
                if (!filmPanelShowing)
                {
                    org.joml.Matrix4f projection = new org.joml.Matrix4f(RenderSystem.getProjectionMatrix());
                    com.mojang.blaze3d.systems.VertexSorter sorting = RenderSystem.getVertexSorting();

                    framebuffer.draw(drawW, drawH);
                    RenderSystem.setProjectionMatrix(projection, sorting);
                }
            }
        }
    }

    private static void reassignFramebuffer(Framebuffer framebuffer)
    {
        MinecraftClient.getInstance().framebuffer = framebuffer;
    }

    public static Framebuffer getClientFramebuffer()
    {
        return clientFramebuffer;
    }

    public static void updateFabulousTransparency(boolean forBBS)
    {
        if (!MinecraftClient.isFabulousGraphicsOrBetter())
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.worldRenderer == null)
        {
            return;
        }

        PostEffectProcessor processor = ((WorldRendererAccessor) mc.worldRenderer).bbs$getTransparencyPostProcessor();
        if (processor == null)
        {
            return;
        }

        Framebuffer targetFb = forBBS ? framebuffer : clientFramebuffer;
        if (targetFb == null)
        {
            return;
        }

        int targetW = targetFb.textureWidth;
        int targetH = targetFb.textureHeight;

        PostEffectProcessorAccessor procAcc = (PostEffectProcessorAccessor) processor;
        procAcc.setMainTarget(targetFb);
        if (procAcc.getTargetsByName() != null)
        {
            procAcc.getTargetsByName().put("minecraft:main", targetFb);
        }

        if (procAcc.getPasses() != null)
        {
            for (PostEffectPass pass : procAcc.getPasses())
            {
                PostEffectPassAccessor passAcc = (PostEffectPassAccessor) pass;
                if (forBBS)
                {
                    if (clientFramebuffer != null && pass.input == clientFramebuffer)
                    {
                        passAcc.setInput(framebuffer);
                    }
                    if (clientFramebuffer != null && pass.output == clientFramebuffer)
                    {
                        passAcc.setOutput(framebuffer);
                    }
                }
                else
                {
                    if (pass.input == framebuffer)
                    {
                        passAcc.setInput(clientFramebuffer);
                    }
                    if (pass.output == framebuffer)
                    {
                        passAcc.setOutput(clientFramebuffer);
                    }
                }

                List<String> names = passAcc.getSamplerNames();
                List<IntSupplier> values = passAcc.getSamplerValues();
                List<Integer> widths = passAcc.getSamplerWidths();
                List<Integer> heights = passAcc.getSamplerHeights();

                if (names != null && values != null)
                {
                    for (int i = 0; i < names.size(); i++)
                    {
                        String name = names.get(i);
                        if ("DiffuseDepthSampler".equals(name))
                        {
                            final Framebuffer depthFb = targetFb;
                            values.set(i, depthFb::getDepthAttachment);
                        }
                        if (widths != null && i < widths.size())
                        {
                            widths.set(i, targetW);
                        }
                        if (heights != null && i < heights.size())
                        {
                            heights.set(i, targetH);
                        }
                    }
                }
            }
        }

        if (procAcc.getWidth() != targetW || procAcc.getHeight() != targetH)
        {
            processor.setupDimensions(targetW, targetH);
        }
    }

    public static void onWorldRenderBegin()
    {
        mchorse.bbs_mod.ui.film.viewport.ViewportSet.worldBegin();

        if (orthoDistance > 0F)
        {
            MinecraftClient.getInstance().chunkCullingEnabled = true;

            if (sodium)
            {
                SodiumUtils.restorePointCameraCulling();
            }
        }

        orthoDistance = -1F;

        MinecraftClient mc = MinecraftClient.getInstance();

        BBSProfiler.enabled = BBSSettings.profilerOverlay != null && BBSSettings.profilerOverlay.get();
        BBSProfiler.frame();
        RenderFrame.nextFrame();
        Gizmo.INSTANCE.forgetPlacement();

        ModelSetupQueue.drain();

        BBSModClient.getVideos().startFrame();
        BBSModClient.getFilms().startRenderFrame(mc./*$ gtd*/getTickDelta()/**/);
        mchorse.bbs_mod.recap.RecapRecorder.onRenderFrame(mc, mc./*$ gtd*/getTickDelta()/**/);

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null)
        {
            menu.startRenderFrame(mc./*$ gtd*/getTickDelta()/**/);
        }

        mchorse.bbs_mod.forms.renderers.AudioFormRenderer.reapOrphans();
        mchorse.bbs_mod.forms.renderers.AudioFormRenderer.clearRipples();
        mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.startFrame();
        mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.collectUnbound();

        renderingWorld = true;
        frameCapturedThisRender = false;

        if (!customSize)
        {
            return;
        }

        toggleFramebuffer(true);
    }

    public static boolean isSodiumLoaded()
    {
        return sodium;
    }

    public static FxOverlay findWorldBend()
    {
        return findOverlay(FxOverlay.WORLD_BEND);
    }

    public static FxOverlay findOverlay(int kind)
    {
        ClipContext context = null;

        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController controller)
        {
            context = controller.getContext();
        }
        else if (customSize && UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel panel)
        {
            context = panel.getRunner().getContext();
        }
        else if (customSize && mchorse.bbs_mod.recap.RecapScene.isActive() && mchorse.bbs_mod.recap.RecapScene.getContext().clips != null)
        {
            context = mchorse.bbs_mod.recap.RecapScene.getContext();
        }

        FxOverlay last = findOverlay(context, kind);

        if (last != null)
        {
            return last;
        }

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            if (controller instanceof WorldFilmController world)
            {
                FxOverlay found = findOverlay(world.getContext(), kind);

                if (found != null)
                {
                    last = found;
                }
            }
        }

        return last;
    }

    private static FxOverlay findOverlay(ClipContext context, int kind)
    {
        if (context == null)
        {
            return null;
        }

        FxOverlay last = null;

        for (FxOverlay overlay : FxClip.getOverlays(context))
        {
            if (overlay.kind == kind)
            {
                last = overlay;
            }
        }

        return last;
    }

    public static void captureWobbleDepth()
    {
        boolean wanted = false;

        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController controller)
        {
            wanted = PostFxRenderer.wantsDepth(controller.getContext());
        }

        if (!wanted && customSize && UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel panel)
        {
            wanted = PostFxRenderer.wantsDepth(panel.getRunner().getContext());
        }

        if (!wanted && customSize && mchorse.bbs_mod.recap.RecapScene.isActive() && mchorse.bbs_mod.recap.RecapScene.getContext().clips != null)
        {
            wanted = PostFxRenderer.wantsDepth(mchorse.bbs_mod.recap.RecapScene.getContext());
        }

        if (!wanted)
        {
            wanted = mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.wantsDepth() || findOverlay(FxOverlay.RAIN) != null;
        }

        if (wanted)
        {
            PostFxRenderer.captureDepth();
        }
    }

    public static void onWorldRenderEnd()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        WorldRain.render(findOverlay(FxOverlay.RAIN));

        if (mchorse.bbs_mod.ui.film.viewport.ViewportSet.skipPostEffects())
        {
            mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.clearQueue();
        }
        else
        {
            mchorse.bbs_mod.forms.renderers.PostProcessFormRenderer.flush();
        }

        mchorse.bbs_mod.camera.controller.StopMotionHold.apply(mc.getFramebuffer());

        if (BBSModClient.getCameraController().getCurrent() instanceof PlayCameraController controller)
        {
            DrawContext drawContext = new DrawContext(mc, mc.getBufferBuilders().getEntityVertexConsumers());
            Batcher2D batcher = new Batcher2D(drawContext);

            FrameOverlays.render(batcher.getContext().getMatrices(), batcher, controller.getContext());
        }

        if (customSize)
        {
            UIBaseMenu currentMenu = UIScreen.getCurrentMenu();

            if (currentMenu instanceof UIDashboard dashboard)
            {
                if (dashboard.getPanels().panel instanceof UIFilmPanel panel)
                {
                    FrameOverlays.render(currentMenu.context.batcher.getContext().getMatrices(), currentMenu.context.batcher, panel.getRunner().getContext());
                }
                else if (mchorse.bbs_mod.recap.RecapScene.isActive() && mchorse.bbs_mod.recap.RecapScene.getContext().clips != null)
                {
                    FrameOverlays.render(currentMenu.context.batcher.getContext().getMatrices(), currentMenu.context.batcher, mchorse.bbs_mod.recap.RecapScene.getContext());
                }
            }
        }

        renderingWorld = false;

        mchorse.bbs_mod.ui.film.viewport.ViewportSet.worldEnd();
    }

    public static void onRenderBeforeScreen()
    {
        if (frameCapturedThisRender)
        {
            return;
        }

        frameCapturedThisRender = true;

        boolean recording = BBSModClient.getVideoRecorder().isRecording();
        boolean frameReady = canRender || !recording;

        if (recording && canRender && mchorse.bbs_mod.recap.RecapScene.isActive())
        {
            if (mchorse.bbs_mod.recap.RecapScene.isTraveling())
            {
                recording = false;
            }
            else if (mchorse.bbs_mod.recap.RecapWorldOverlay.isSettled())
            {
                mchorse.bbs_mod.recap.RecapWorldOverlay.frameTaken();
            }
            else if (mchorse.bbs_mod.recap.RecapWorldOverlay.holdFrame())
            {
                recording = false;
            }
        }

        if (canRender || !recording)
        {
            String pack = getCurveValue(ScreenShaderGraphClip.PACK, ScreenShaderGraphClip::getPacks);
            boolean scrubbing = UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel panel && !panel.isRunning();

            if (!ShaderPackDirector.update(pack, recording || !scrubbing, recording))
            {
                recording = false;
            }
        }

        if (!FilmChunks.update(BBSModClient.getVideoRecorder().isRecording(), recording && canRender))
        {
            recording = false;
        }

        boolean needsExportFrame = pendingExportResolutionAction != null || recording;

        if (needsExportFrame && frameReady)
        {
            captureExportFrame();
        }

        if (recording && canRender)
        {
            BBSModClient.getMinecraftSoundCapture().captureFrame();
            BBSModClient.getVideoRecorder().recordFrame();
        }


        if (customSize)
        {
            toggleFramebuffer(false);
        }

        if (frameReady)
        {
            runPendingExportAction();
        }
    }

    private static void runPendingExportAction()
    {
        if (pendingExportResolutionAction == null)
        {
            return;
        }

        Runnable action = pendingExportResolutionAction;

        pendingExportResolutionAction = null;

        MinecraftClient.getInstance().execute(action);
    }

    public static int getExportFboId()
    {
        if (exportFramebuffer != null && exportFramebuffer.id > 0)
        {
            return exportFramebuffer.id;
        }
        if (framebuffer != null && framebuffer.fbo > 0)
        {
            return framebuffer.fbo;
        }
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.getFramebuffer() != null)
        {
            return mc.getFramebuffer().fbo;
        }
        return 0;
    }

    public static mchorse.bbs_mod.graphics.Framebuffer getExportFramebuffer()
    {
        return exportFramebuffer;
    }

    public static void setExportFramebuffer(mchorse.bbs_mod.graphics.Framebuffer fbo)
    {
        exportFramebuffer = fbo;
    }

    public static mchorse.bbs_mod.graphics.Framebuffer getOrCreateExportFramebuffer(int targetWidth, int targetHeight)
    {
        targetWidth = Math.max(2, targetWidth);
        targetHeight = Math.max(2, targetHeight);

        Texture texture = getTexture();

        if (exportFramebuffer == null || texture.width != targetWidth || texture.height != targetHeight)
        {
            if (exportFramebuffer != null)
            {
                exportFramebuffer.delete();
                exportFramebuffer = null;
            }
            texture.bind();
            texture.setSize(targetWidth, targetHeight);
            texture.unbind();

            exportFramebuffer = new mchorse.bbs_mod.graphics.Framebuffer();
            exportFramebuffer.attach(texture, GL30.GL_COLOR_ATTACHMENT0);
            exportFramebuffer.unbind();
        }

        return exportFramebuffer;
    }

    public static void captureExportFrame()
    {
        int targetWidth = Math.max(2, getVideoWidth());
        int targetHeight = Math.max(2, getVideoHeight());

        getOrCreateExportFramebuffer(targetWidth, targetHeight);

        if (framebuffer == null || exportFramebuffer == null)
        {
            return;
        }

        int prevRead = GL30.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL30.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, framebuffer.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, exportFramebuffer.id);

        float r;
        float g;
        float b;

        if (BBSRendering.isChromaSky())
        {
            Color color = Color.rgba(BBSRendering.getChromaArgb());

            r = color.r;
            g = color.g;
            b = color.b;
        }
        else
        {
            r = fogRed;
            g = fogGreen;
            b = fogBlue;
        }

        GL11.glClearColor(r, g, b, 1F);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL30.glBlitFramebuffer(
            0, 0, framebuffer.textureWidth, framebuffer.textureHeight,
            0, 0, targetWidth, targetHeight,
            GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR
        );

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
    }


    public static void scheduleAfterNextExportFrame(Runnable action)
    {
        pendingExportResolutionAction = action;
    }

    public static void onRenderChunkLayer(MatrixStack stack)
    {
        WorldRenderContextImpl worldRenderContext = new WorldRenderContextImpl();
        MinecraftClient mc = MinecraftClient.getInstance();

        //? if >=1.21 {
        /*worldRenderContext.prepare(
            mc.worldRenderer, mc.getRenderTickCounter(), false,
            mc.gameRenderer.getCamera(), mc.gameRenderer, mc.gameRenderer.getLightmapTextureManager(),
            RenderSystem.getProjectionMatrix(), new Matrix4f(stack.peek().getPositionMatrix()), mc.getBufferBuilders().getEntityVertexConsumers(), null, false, mc.world
        );
        worldRenderContext.setMatrixStack(stack);
        *///?} else {
        worldRenderContext.prepare(
            mc.worldRenderer, stack, mc.getTickDelta(), mc.getRenderTime(), false,
            mc.gameRenderer.getCamera(), mc.gameRenderer, mc.gameRenderer.getLightmapTextureManager(),
            RenderSystem.getProjectionMatrix(), mc.getBufferBuilders().getEntityVertexConsumers(), null, false, mc.world
        );
        //?}

        if (isIrisShadersEnabled())
        {
            renderCoolStuff(worldRenderContext);
        }
    }

    public static void renderHud(DrawContext drawContext, float tickDelta)
    {
        Batcher2D batcher2D = new Batcher2D(drawContext);

        BBSModClient.getFilms().renderHud(batcher2D, tickDelta);
        StructureWand.renderHud(batcher2D);
        mchorse.bbs_mod.nav.NavigationWandController.renderHud(batcher2D);
        mchorse.bbs_mod.physics.InWorldPhysicsTool.renderHud(batcher2D);
        VehicleRide.renderHud(batcher2D, tickDelta);
        SeatSession.renderHud(batcher2D);
    }

    public static void renderRecordingTimerOverlay(Batcher2D batcher2D, String label)
    {
        renderRecordingTimerOverlay(batcher2D, label, 5, 5);
    }

    public static void renderRecordingTimerOverlay(Batcher2D batcher2D, String label, int x, int y)
    {
        int iconX = x + 16;

        batcher2D.icon(Icons.SPHERE, Colors.RED | Colors.A100, iconX, y, 1F, 0F);
        batcher2D.textCard(label, iconX + 3, y + 4, Colors.WHITE, Colors.A50);
    }

    private static boolean entityPassRenderLast;

    public static void beginEntityPass()
    {
        entityPassRenderLast = FormRenderLast.open();
    }

    public static void endEntityPass()
    {
        FormRenderLast.close(entityPassRenderLast);

        entityPassRenderLast = false;
    }

    public static void renderCoolStuff(WorldRenderContext worldRenderContext)
    {
        boolean renderLast = FormRenderLast.open();

        try
        {
            if (MinecraftClient.getInstance().currentScreen instanceof UIScreen screen)
            {
                screen.renderInWorld(worldRenderContext);
            }

            BBSModClient.getFilms().render(worldRenderContext);

            mchorse.bbs_mod.recap.RecapScene.renderStage(worldRenderContext);
            mchorse.bbs_mod.recap.RecapScene.renderActor(worldRenderContext);
            mchorse.bbs_mod.recap.RecapScene.renderEntities(worldRenderContext);
            mchorse.bbs_mod.recap.RecapPathPreview.render(worldRenderContext);
        }
        finally
        {
            FormRenderLast.close(renderLast);
        }
    }

    public static boolean isOptifinePresent()
    {
        return optifine;
    }

    public static boolean isRenderingWorld()
    {
        return renderingWorld;
    }

    public static void setOrthoDistance(float distance)
    {
        orthoDistance = distance;

        if (distance > 0F)
        {
            MinecraftClient.getInstance().chunkCullingEnabled = false;

            if (sodium)
            {
                SodiumUtils.disablePointCameraCulling();
            }
        }
    }

    public static boolean isOrthoActive()
    {
        return orthoDistance > 0F;
    }

    public static Matrix4f getOrthoProjection(GameRenderer renderer, Matrix4f perspective, float minHalfHeight)
    {
        if (orthoDistance <= 0F)
        {
            return perspective;
        }

        float tanHalfFov = 1F / perspective.m11();
        float aspect = perspective.m11() / perspective.m00();
        float halfHeight = Math.max(minHalfHeight, orthoDistance * tanHalfFov);
        float halfWidth = halfHeight * aspect;

        float near = -minHalfHeight;
        float far = renderer.getFarPlaneDistance();

        return new Matrix4f().setOrtho(-halfWidth, halfWidth, -halfHeight, halfHeight, near, far);
    }

    public static boolean isIrisLoaded()
    {
        return iris;
    }

    public static float getSunPathRotation()
    {
        return iris && IrisUtils.isShaderPackEnabled() ? IrisUtils.getSunPathRotation() : 0F;
    }

    public static boolean isIrisShadersEnabled()
    {
        if (!iris)
        {
            return false;
        }

        return IrisUtils.isShaderPackEnabled();
    }

    public static boolean isIrisWorldShadersEnabled()
    {
        return iris && renderingWorld && IrisUtils.shouldOverrideShaders();
    }

    public static void renderOffscreen(Runnable render)
    {
        if (iris)
        {
            IrisUtils.renderOffscreen(render);
        }
        else
        {
            render.run();
        }
    }

    public static boolean isIrisShadowPass()
    {
        if (!iris)
        {
            return false;
        }

        return IrisUtils.isShadowPass();
    }

    public static boolean beginIrisBufferUpload(BufferBuilder builder)
    {
        if (!iris)
        {
            return false;
        }

        return IrisUtils.beginBufferUpload(builder);
    }

    public static void endIrisBufferUpload(boolean extended)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.endBufferUpload(extended);
    }

    public static void setIrisMainBound(boolean bound)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.setMainBound(bound);
    }

    public static void trackTexture(Texture texture)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.trackTexture(texture);
    }

    public static float[] calculateTangents(float[] t, float[] v, float[] n, float[] u)
    {
        if (!iris)
        {
            return t;
        }

        return IrisUtils.calculateTangents(t, v, n, u);
    }

    public static float[] calculateTangents(float[] v, float[] n, float[] u)
    {
        if (!iris)
        {
            return v;
        }

        return IrisUtils.calculateTangents(v, n, u);
    }

    public static void addUniforms(List<CachedUniform> list, Map<String, ShaderCurves.ShaderVariable> variableMap)
    {
        if (!iris)
        {
            return;
        }

        IrisUtils.addUniforms(list, variableMap);
    }

    public static List<String> getShadersSliderOptions()
    {
        if (!iris)
        {
            return Collections.emptyList();
        }

        return IrisUtils.getSliderProperties();
    }

    public static Map<String, String> getShadersLanguageMap(String language)
    {
        if (!iris)
        {
            return Collections.emptyMap();
        }

        return IrisUtils.getShadersLanguageMap(language);
    }

    public static Long getTimeOfDay()
    {
        Double value = getCurveValue(ShaderCurves.SUN_ROTATION, CurveClip::getValues);

        if (value != null)
        {
            return (long) (value * 1000L);
        }

        return mchorse.bbs_mod.recap.RecapScene.timeOfDay();
    }

    private static boolean fullbright;

    private static boolean inFilmEditor()
    {
        return UIScreen.getCurrentMenu() instanceof UIDashboard dashboard && dashboard.getPanels().panel instanceof UIFilmPanel;
    }

    public static boolean isFullbright()
    {
        if (fullbright && (BBSModClient.getVideoRecorder().isRecording() || !inFilmEditor()))
        {
            fullbright = false;
        }

        return fullbright;
    }

    public static void setFullbright(boolean enabled)
    {
        fullbright = enabled;
    }

    public static Double getBrightness()
    {
        return getCurveValue(ShaderCurves.BRIGHTNESS, CurveClip::getValues);
    }

    public static Double getThunder()
    {
        Double value = getCurveValue(ShaderCurves.WEATHER, CurveClip::getValues);

        return value == null ? null : Double.valueOf(Math.min(Math.max(value - 1D, 0D), 1D));
    }

    public static Double getWeather()
    {
        return getWeather(true);
    }

    public static Double getWeather(boolean clientWorld)
    {
        Double value = getCurveValue(ShaderCurves.WEATHER, CurveClip::getValues);

        if (value != null)
        {
            return Math.min(Math.max(value, 0D), 1D);
        }

        if (!clientWorld)
        {
            return null;
        }

        return mchorse.bbs_mod.recap.RecapScene.weather();
    }

    public static float getSunHorizontalRotation()
    {
        Double value = getCurveValue(ShaderCurves.SUN_HORIZONTAL_ROTATION, CurveClip::getValues);

        return value == null ? 0F : value.floatValue();
    }

    public static Integer getChromaSkyColorArgb()
    {
        return getCurveValue(CurveClip.CHROMA_SKY_COLOR, CurveClip::getColorValues);
    }

    public static final int GREEN_SCREEN_COLOR = 0xFF00FF00;

    private static boolean greenScreen;

    public static boolean isGreenScreen()
    {
        return greenScreen;
    }

    public static void setGreenScreen(boolean enabled)
    {
        greenScreen = enabled;
    }

    public static boolean isChromaSky()
    {
        return greenScreen || BBSSettings.chromaSkyEnabled.get();
    }

    public static boolean isChromaHidingTerrain()
    {
        return greenScreen || (BBSSettings.chromaSkyEnabled.get() && !BBSSettings.chromaSkyTerrain.get()) || mchorse.bbs_mod.recap.RecapScene.hidesBlocks();
    }

    public static int getChromaArgb()
    {
        if (greenScreen)
        {
            return GREEN_SCREEN_COLOR;
        }

        Integer fromCurve = getChromaSkyColorArgb();

        return fromCurve != null ? fromCurve : BBSSettings.chromaSkyColor.get();
    }

    private static <T> T getCurveValue(String key, Function<CameraClipContext, Map<String, T>> values)
    {
        if (!MinecraftClient.getInstance().isOnThread())
        {
            return null;
        }

        if (BBSModClient.getCameraController().getCurrent() instanceof CameraWorkCameraController controller)
        {
            T value = values.apply(controller.getContext()).get(key);

            if (value != null)
            {
                return value;
            }
        }

        if (BBSModClient.getFilms() != null)
        {
            for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
            {
                if (controller instanceof WorldFilmController worldFilm)
                {
                    T value = values.apply(worldFilm.getContext()).get(key);

                    if (value != null)
                    {
                        return value;
                    }
                }
            }
        }

        return null;
    }

    public static Function<VertexConsumer, VertexConsumer> getColorConsumer(Color color)
    {
        if (sodium)
        {
            return (b) -> SodiumUtils.createVertexBuffer(b, color);
        }

        return (b) -> new RecolorVertexConsumer(b, color);
    }
}