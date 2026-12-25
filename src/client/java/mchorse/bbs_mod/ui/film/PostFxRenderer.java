package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.utils.Bufs;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.compat.VeloceCompat;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.fx.FxClip;
import mchorse.bbs_mod.camera.clips.fx.FxOverlay;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.client.ShaderGraphPrograms;
import mchorse.bbs_mod.shadergraph.ShaderGraphCode;
import mchorse.bbs_mod.shadergraph.ShaderGraphFrame;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.clips.ClipContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.util.Arrays;
import java.util.List;

public class PostFxRenderer
{
    private static SimpleFramebuffer scratch;
    private static boolean failed;

    private static SimpleFramebuffer outside;

    private static SimpleFramebuffer worldDepth;
    private static boolean depthCaptured;

    private static boolean hasTurn;
    private static float turnTime;
    private static float turnYaw;
    private static float turnPitch;
    private static long turnStamp;
    private static double turnX;
    private static double turnY;
    private static double turnSpeed;

    private static final double MAX_BLUR = 0.2D;

    public record Volume(List<FxOverlay> overlays, Box box) {}

    public record Box(Matrix4f toWorld, float halfWidth, float height, float halfLength, float blend) {}

    public static void purge()
    {
        for (SimpleFramebuffer buffer : new SimpleFramebuffer[] {scratch, outside, worldDepth, dofCoc, dofUp, dofLeft})
        {
            if (buffer != null)
            {
                buffer.delete();
            }
        }

        scratch = null;
        outside = null;
        worldDepth = null;
        dofCoc = null;
        dofUp = null;
        dofLeft = null;
        depthCaptured = false;
        failed = false;
        dofFailed = false;
        libraryFailed = false;

        ShaderGraphPrograms.purge();
    }

    public static boolean wantsDepth(ClipContext context)
    {
        if (context == null)
        {
            return false;
        }

        for (FxOverlay overlay : FxClip.getOverlays(context))
        {
            if (overlay.kind == FxOverlay.SHADER_GRAPH && overlay.graph.code().depth())
            {
                return true;
            }

            if (overlay.kind == FxOverlay.WORLD_WOBBLE || overlay.kind == FxOverlay.DEPTH_OF_FIELD || overlay.kind == FxOverlay.RAIN)
            {
                return true;
            }

            if (overlay.kind == FxOverlay.LIBRARY && overlay.params[10] > 0.5F)
            {
                return true;
            }
        }

        return false;
    }

    public static void captureDepth()
    {
        if (failed)
        {
            return;
        }

        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();

        if (main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        try
        {
            if (worldDepth == null)
            {
                worldDepth = new SimpleFramebuffer(main.textureWidth, main.textureHeight, true, MinecraftClient.IS_SYSTEM_MAC);
            }
            else if (worldDepth.textureWidth != main.textureWidth || worldDepth.textureHeight != main.textureHeight)
            {
                worldDepth.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
            }

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, worldDepth.fbo);
            GL30.glBlitFramebuffer(0, 0, main.textureWidth, main.textureHeight, 0, 0, main.textureWidth, main.textureHeight, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);

            depthCaptured = true;
        }
        catch (Throwable e)
        {
            depthCaptured = false;
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
        }
    }

    public static void renderRipples(List<FxOverlay> ripples)
    {
        if (failed || ripples.isEmpty())
        {
            return;
        }

        ShaderProgram program = BBSShaders.getPostFxProgram();
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();

        if (program == null || main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        captureDepth();

        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int[] viewport = new int[4];

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);

        try (VeloceCompat.Scope ignored = VeloceCompat.enterPortalOrPostFxScope())
        {
            if (scratch == null)
            {
                scratch = new SimpleFramebuffer(main.textureWidth, main.textureHeight, true, MinecraftClient.IS_SYSTEM_MAC);
            }
            else if (scratch.textureWidth != main.textureWidth || scratch.textureHeight != main.textureHeight)
            {
                scratch.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
            }

            boolean depth = depthCaptured;
            float far = MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance();

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(false);

            for (FxOverlay ripple : ripples)
            {
                ripple.params[13] = 0.05F;
                ripple.params[14] = far;
                ripple.params[15] = depth ? 1F : 0F;

                pass(program, main, ripple);
            }
        }
        catch (Throwable e)
        {
            failed = true;

            System.err.println("[BBS] Post-production effects failed and are switched off for this session:");
            e.printStackTrace();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    public static void renderVolumes(List<Volume> volumes, Matrix4f toWorld)
    {
        if (failed || volumes.isEmpty())
        {
            return;
        }

        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();

        if (main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        try (VeloceCompat.Scope ignored = VeloceCompat.enterPortalOrPostFxScope())
        {
            if (scratch == null)
            {
                scratch = new SimpleFramebuffer(main.textureWidth, main.textureHeight, true, MinecraftClient.IS_SYSTEM_MAC);
            }
            else if (scratch.textureWidth != main.textureWidth || scratch.textureHeight != main.textureHeight)
            {
                scratch.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
            }

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(false);

            int libraryDepth = -1;

            for (Volume volume : volumes)
            {
                boolean inside = volume.box() != null;

                for (FxOverlay overlay : volume.overlays())
                {
                    if (libraryDepth < 0 && (inside || overlay.params[10] > 0.5F))
                    {
                        libraryDepth = depthCaptured && worldDepth != null && hasDepth(main.textureWidth, main.textureHeight) ? 1 : 0;
                    }
                }

                if (inside && (libraryDepth != 1 || BBSShaders.getPostFxVolumeProgram() == null))
                {
                    continue;
                }

                if (inside)
                {
                    keepOutside(main);
                }

                for (FxOverlay overlay : volume.overlays())
                {
                    if (overlay.kind == FxOverlay.SHADER_GRAPH)
                    {
                        graphPass(main, overlay.graph);
                    }
                    else
                    {
                        libraryPass(main, overlay, overlay.params[10] > 0.5F && libraryDepth == 1);
                    }
                }

                if (inside)
                {
                    restoreOutside(main, volume.box(), toWorld);
                }
            }
        }
        catch (Throwable e)
        {
            failed = true;

            System.err.println("[BBS] Post-process volumes failed and post-production is switched off for this session:");
            e.printStackTrace();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    public static int copyScene(Framebuffer main)
    {
        if (scratch == null)
        {
            scratch = new SimpleFramebuffer(main.textureWidth, main.textureHeight, true, MinecraftClient.IS_SYSTEM_MAC);
        }
        else if (scratch.textureWidth != main.textureWidth || scratch.textureHeight != main.textureHeight)
        {
            scratch.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
        }

        copyColor(main, scratch);

        return scratch.getColorAttachment();
    }

    public static int getWorldDepth(Framebuffer main)
    {
        boolean usable = depthCaptured && worldDepth != null && worldDepth.textureWidth == main.textureWidth && worldDepth.textureHeight == main.textureHeight;

        return usable && hasDepth(main.textureWidth, main.textureHeight) ? worldDepth.getDepthAttachment() : -1;
    }

    private static void copyColor(Framebuffer from, Framebuffer to)
    {
        int w = from.textureWidth;
        int h = from.textureHeight;

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
    }

    private static void keepOutside(Framebuffer main)
    {
        if (outside == null)
        {
            outside = new SimpleFramebuffer(main.textureWidth, main.textureHeight, false, MinecraftClient.IS_SYSTEM_MAC);
        }
        else if (outside.textureWidth != main.textureWidth || outside.textureHeight != main.textureHeight)
        {
            outside.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
        }

        copyColor(main, outside);
    }

    private static void restoreOutside(Framebuffer main, Box box, Matrix4f toWorld)
    {
        ShaderProgram program = BBSShaders.getPostFxVolumeProgram();

        copyColor(main, scratch);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        GlStateManager._viewport(0, 0, main.textureWidth, main.textureHeight);

        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, scratch.getColorAttachment());
        RenderSystem.setShaderTexture(1, worldDepth.getDepthAttachment());
        RenderSystem.setShaderTexture(2, outside.getColorAttachment());

        set(program, "ScreenToWorld", toWorld);
        set(program, "BoxToWorld", box.toWorld());
        set(program, "WorldToBox", new Matrix4f(box.toWorld()).invert());
        set(program, "BoxSize", box.halfWidth(), box.height(), box.halfLength(), box.blend());

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    public static void render(MatrixStack stack, Batcher2D batcher, ClipContext context)
    {
        if (failed)
        {
            return;
        }

        List<FxOverlay> overlays = FxClip.getOverlays(context);

        if (overlays.isEmpty())
        {
            depthCaptured = false;

            return;
        }

        ShaderProgram program = BBSShaders.getPostFxProgram();
        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();

        if (main == null || main.textureWidth <= 0 || main.textureHeight <= 0)
        {
            return;
        }

        int prevRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDraw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);

        try (VeloceCompat.Scope ignored = VeloceCompat.enterPortalOrPostFxScope())
        {
            if (scratch == null)
            {
                scratch = new SimpleFramebuffer(main.textureWidth, main.textureHeight, true, MinecraftClient.IS_SYSTEM_MAC);
            }
            else if (scratch.textureWidth != main.textureWidth || scratch.textureHeight != main.textureHeight)
            {
                scratch.resize(main.textureWidth, main.textureHeight, MinecraftClient.IS_SYSTEM_MAC);
            }

            resolveMotionBlur(overlays, context, main);

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.depthMask(false);

            FxOverlay lens = null;

            for (FxOverlay overlay : overlays)
            {
                if (overlay.kind == FxOverlay.DEPTH_OF_FIELD)
                {
                    lens = overlay;
                }
            }

            if (lens != null && program != null)
            {
                depthOfField(program, main, lens);
            }

            int libraryDepth = -1;

            for (FxOverlay overlay : overlays)
            {
                if (overlay.kind == FxOverlay.LIBRARY)
                {
                    if (libraryDepth < 0 && overlay.params[10] > 0.5F)
                    {
                        libraryDepth = depthCaptured && worldDepth != null && hasDepth(main.textureWidth, main.textureHeight) ? 1 : 0;
                    }

                    libraryPass(main, overlay, overlay.params[10] > 0.5F && libraryDepth == 1);
                }
                else if (overlay.kind == FxOverlay.SHADER_GRAPH)
                {
                    graphPass(main, overlay.graph);
                }
                else if (program != null && overlay.kind != FxOverlay.DEPTH_OF_FIELD && overlay.kind != FxOverlay.TRANSFORM && overlay.kind != FxOverlay.WORLD_BEND && overlay.kind != FxOverlay.RAIN)
                {
                    pass(program, main, overlay);
                }
            }

            for (FxOverlay overlay : overlays)
            {
                if (overlay.kind == FxOverlay.TRANSFORM && program != null)
                {
                    resolveTransform(overlay, main.textureWidth, main.textureHeight);
                    pass(program, main, overlay);
                }
            }
        }
        catch (Throwable e)
        {
            failed = true;

            System.err.println("[BBS] Post-production effects failed and are switched off for this session:");
            e.printStackTrace();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevRead);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDraw);
            depthCaptured = false;

            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private static void resolveMotionBlur(List<FxOverlay> overlays, ClipContext context, Framebuffer main)
    {
        boolean any = false;

        for (FxOverlay overlay : overlays)
        {
            any |= overlay.kind == FxOverlay.MOTION_BLUR;
        }

        if (!any)
        {
            hasTurn = false;

            return;
        }

        Camera camera = BBSModClient.getCameraController().camera;
        float time = context.ticks + context.transition;
        float yaw = camera.rotation.y;
        float pitch = camera.rotation.x;
        long now = System.nanoTime();

        if (hasTurn)
        {
            float seconds = (time - turnTime) / 20F;

            if (seconds > 0.0001F && seconds <= 0.2F)
            {
                float dYaw = yaw - turnYaw;

                dYaw -= (float) (Math.PI * 2D) * Math.round(dYaw / (float) (Math.PI * 2D));

                double tanHalf = Math.tan(Math.max(camera.fov, 0.01F) / 2D);
                double aspect = main.textureWidth / (double) Math.max(main.textureHeight, 1);

                turnX = -Math.tan(dYaw) / (2D * tanHalf * aspect) / seconds;
                turnY = Math.tan(pitch - turnPitch) / (2D * tanHalf) / seconds;

                double speed = Math.sqrt(dYaw * (double) dYaw + (pitch - turnPitch) * (double) (pitch - turnPitch)) / seconds;

                turnSpeed += (speed - turnSpeed) * 0.6D;
            }
            else if (seconds != 0F || now - turnStamp > 2_000_000L)
            {
                turnX = 0D;
                turnY = 0D;
                turnSpeed = 0D;
            }
        }

        if (!hasTurn || time != turnTime)
        {
            turnTime = time;
            turnYaw = yaw;
            turnPitch = pitch;
            turnStamp = now;
        }

        hasTurn = true;

        double fps = Math.max(BBSSettings.videoFrameRate.get(), 1);

        for (FxOverlay overlay : overlays)
        {
            if (overlay.kind != FxOverlay.MOTION_BLUR)
            {
                continue;
            }

            double threshold = Math.toRadians(Math.max(overlay.params[7], 1F));
            double whip = Math.max(overlay.params[6], 1F);
            double excess = Math.min(Math.max((turnSpeed - threshold) / threshold, 0D), 1D);
            double dynamic = 1D + (whip - 1D) * excess * excess * (3D - 2D * excess);

            double reach = overlay.params[0] * overlay.params[1] * dynamic / fps;
            double x = turnX * reach + overlay.params[2];
            double y = turnY * reach;
            double length = Math.sqrt(x * x + y * y);

            if (length > MAX_BLUR)
            {
                x *= MAX_BLUR / length;
                y *= MAX_BLUR / length;
            }

            overlay.params[4] = (float) x;
            overlay.params[5] = (float) y;
        }
    }

    private static boolean hasDepth(int w, int h)
    {
        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, worldDepth.fbo);

        try (MemoryStack memory = MemoryStack.stackPush())
        {
            FloatBuffer pixel = memory.mallocFloat(1);

            for (int i = 1; i < 6; i++)
            {
                for (int j = 1; j < 6; j++)
                {
                    GL11.glReadPixels(w * i / 6, h * j / 6, 1, 1, GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, pixel);

                    if (pixel.get(0) < 0.99999F)
                    {
                        return true;
                    }
                }
            }
        }

        return false;
    }

    private static void resolveTransform(FxOverlay overlay, int w, int h)
    {
        float[] p = overlay.params;

        if (p[23] != 0F)
        {
            return;
        }

        double rot = Math.toRadians(p[2]);
        double cos = Math.cos(rot);
        double sin = Math.sin(rot);
        double sx = Math.max(Math.abs(p[3]), 1.0E-4D) * Math.signum(p[3] == 0F ? 1F : p[3]);
        double sy = Math.max(Math.abs(p[4]), 1.0E-4D) * Math.signum(p[4] == 0F ? 1F : p[4]);
        double cx = w / 2D;
        double cy = h / 2D;
        float posX = (float) (p[0] * w);
        float posY = (float) (p[1] * h);

        p[0] = (float) (cos / sx);
        p[1] = (float) (sin / sx);
        p[2] = (float) (-sin / sy);
        p[3] = (float) (cos / sy);
        p[4] = (float) (cx + posX);
        p[5] = (float) (cy + posY);
        p[6] = (float) cx;
        p[7] = (float) cy;
        p[23] = 1F;
    }

    private static void pass(ShaderProgram program, Framebuffer main, FxOverlay overlay)
    {
        int w = main.textureWidth;
        int h = main.textureHeight;

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scratch.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        boolean wobble = overlay.kind == FxOverlay.WORLD_WOBBLE;

        if (wobble)
        {
            overlay.params[5] = 0.05F;
            overlay.params[6] = MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance();
            overlay.params[7] = depthCaptured && hasDepth(w, h) ? 1F : 0F;
        }

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        GlStateManager._viewport(0, 0, w, h);

        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, scratch.getColorAttachment());
        boolean depthPass = wobble || overlay.kind == FxOverlay.RIPPLE;

        RenderSystem.setShaderTexture(1, depthPass && worldDepth != null ? worldDepth.getDepthAttachment() : scratch.getColorAttachment());

        set(program, "Mode", overlay.kind);
        set(program, "Size", w, h);

        float[] p = overlay.params;

        for (int i = 0; i < 6; i++)
        {
            set(program, "U" + i, p[i * 4], p[i * 4 + 1], p[i * 4 + 2], p[i * 4 + 3]);
        }

        BufferBuilder builder;

        builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    private static void graphPass(Framebuffer main, ShaderGraphFrame frame)
    {
        ShaderGraphCode code = frame.code();
        ShaderProgram program = ShaderGraphPrograms.get(code);

        if (program == null)
        {
            return;
        }

        int w = main.textureWidth;
        int h = main.textureHeight;
        boolean depth = code.depth() && depthCaptured && worldDepth != null && hasDepth(w, h);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scratch.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        GlStateManager._viewport(0, 0, w, h);

        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, scratch.getColorAttachment());
        RenderSystem.setShaderTexture(1, depth ? worldDepth.getDepthAttachment() : scratch.getColorAttachment());

        set(program, "Size", w, h);
        set(program, "Time", frame.seconds());
        set(program, "Intensity", frame.intensity());
        set(program, "DepthInfo", 0.05F, MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), depth ? 1F : 0F);

        if (code.sun())
        {
            Vector3f sun = sunOnScreen(w, h);

            set(program, "Sun", sun.x, sun.y, sun.z);
        }

        for (int i = 0; i < code.parameters().size(); i++)
        {
            set(program, code.parameters().get(i).uniform(), frame.values()[i]);
        }

        for (int i = 0; i < code.constantGroups(); i++)
        {
            set(program, "K" + i, Arrays.copyOfRange(code.constants(), i * 4, i * 4 + 4));
        }

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    private static Vector3f sunOnScreen(int w, int h)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null)
        {
            return new Vector3f(0.5F, 0.5F, 0F);
        }

        Camera camera = BBSModClient.getCameraController().camera;
        double angle = mc.world.getSkyAngle(mc./*$ gtd*/getTickDelta()/**/) * Math.PI * 2D;
        double path = Math.toRadians(BBSRendering.getSunPathRotation());

        Vector3f sun = new Vector3f(0F, (float) Math.cos(angle), (float) Math.sin(angle))
            .rotateZ((float) path)
            .rotateY((float) Math.toRadians(-90F + BBSRendering.getSunHorizontalRotation()));
        float height = sun.y;
        Vector3f eye = new Matrix4f()
            .rotateZ(camera.rotation.z)
            .rotateX(camera.rotation.x)
            .rotateY(camera.rotation.y)
            .transformDirection(sun);

        if (eye.z >= -0.001F)
        {
            return new Vector3f(0.5F, 0.5F, 0F);
        }

        float tan = (float) Math.tan(Math.max(camera.fov, 0.01F) / 2F);
        float x = eye.x / -eye.z / (tan * w / Math.max(h, 1)) * 0.5F + 0.5F;
        float y = eye.y / -eye.z / tan * 0.5F + 0.5F;
        float day = Math.min(Math.max((height + 0.05F) / 0.1F, 0F), 1F);
        float outside = Math.max(Math.max(-x, x - 1F), Math.max(Math.max(-y, y - 1F), 0F));

        return new Vector3f(x, y, day * Math.max(1F - outside / 0.5F, 0F));
    }

    private static void libraryPass(Framebuffer main, FxOverlay overlay, boolean depth)
    {
        ShaderProgram library = BBSShaders.getPostFxLibraryProgram();

        if (library == null || libraryFailed)
        {
            return;
        }

        try
        {
            drawLibraryPass(library, main, overlay, depth);
        }
        catch (Throwable e)
        {
            libraryFailed = true;

            System.err.println("[BBS] The post-process effect library (postfx_lib) failed while drawing effect mode " + (int) overlay.params[0] + " and is switched off for this session:");
            e.printStackTrace();
        }
    }

    private static boolean libraryFailed;

    public static boolean drawLibrary(int target, int w, int h, int first, int second, float mode, float intensity, float p0, float p1, float p2, float p3, float r, float g, float b, float seconds, float extraX, float extraY)
    {
        ShaderProgram library = BBSShaders.getPostFxLibraryProgram();

        if (library == null || libraryFailed || w <= 0 || h <= 0)
        {
            return false;
        }

        try
        {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target);
            GlStateManager._viewport(0, 0, w, h);

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();
            RenderSystem.setShader(() -> library);
            RenderSystem.setShaderTexture(0, first);
            RenderSystem.setShaderTexture(1, second);

            set(library, "Mode", mode);
            set(library, "Size", w, h);
            set(library, "Time", seconds);
            set(library, "Intensity", intensity);
            set(library, "P", p0, p1, p2, p3);
            set(library, "Tint", r, g, b);
            set(library, "DepthInfo", extraX, extraY, 0F);

            BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

            builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
            builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
            builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
            builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

            Bufs.draw(builder);

            return true;
        }
        catch (Throwable e)
        {
            libraryFailed = true;

            System.err.println("[BBS] The post-process effect library (postfx_lib) failed in Catalyst Studio (mode " + (int) mode + ") and is switched off for this session:");
            e.printStackTrace();

            return false;
        }
    }

    private static void drawLibraryPass(ShaderProgram library, Framebuffer main, FxOverlay overlay, boolean depth)
    {

        int w = main.textureWidth;
        int h = main.textureHeight;
        float[] p = overlay.params;

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
        GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, scratch.fbo);
        GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
        GlStateManager._viewport(0, 0, w, h);

        RenderSystem.setShader(() -> library);
        RenderSystem.setShaderTexture(0, scratch.getColorAttachment());
        RenderSystem.setShaderTexture(1, depth ? worldDepth.getDepthAttachment() : scratch.getColorAttachment());

        set(library, "Mode", p[0]);
        set(library, "Size", w, h);
        set(library, "Time", p[9]);
        set(library, "Intensity", p[1]);
        set(library, "P", p[2], p[3], p[4], p[5]);
        set(library, "Tint", p[6], p[7], p[8]);
        set(library, "DepthInfo", 0.05F, MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance(), depth ? 1F : 0F);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    private static SimpleFramebuffer dofCoc;
    private static SimpleFramebuffer dofUp;
    private static SimpleFramebuffer dofLeft;
    private static boolean dofFailed;

    private static final float DOF_MAX_RADIUS = 0.15F;

    private static final float DOF_GENERAL_RADIUS = 0.02F;

    private static final int DOF_TAPS = 128;

    private static SimpleFramebuffer dofBuffer(SimpleFramebuffer buffer, int w, int h)
    {
        boolean fresh = false;

        if (buffer == null)
        {
            buffer = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
            fresh = true;
        }
        else if (buffer.textureWidth != w || buffer.textureHeight != h)
        {
            buffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
            fresh = true;
        }

        if (fresh)
        {
            int previous = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);

            GlStateManager._bindTexture(buffer.getColorAttachment());
            GlStateManager._texImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA16F, w, h, 0, GL11.GL_RGBA, GL11.GL_FLOAT, null);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            GlStateManager._bindTexture(previous);
        }

        return buffer;
    }

    private static void depthOfField(ShaderProgram program, Framebuffer main, FxOverlay overlay)
    {
        if (dofFailed)
        {
            return;
        }

        int w = main.textureWidth;
        int h = main.textureHeight;

        try
        {
            dofCoc = dofBuffer(dofCoc, w, h);
            dofUp = dofBuffer(dofUp, w, h);
            dofLeft = dofBuffer(dofLeft, w, h);

            boolean depth = depthCaptured && worldDepth != null && hasDepth(w, h);
            float[] p = overlay.params;
            float far = MinecraftClient.getInstance().gameRenderer.getFarPlaneDistance();
            float maxRadius = Math.max(DOF_MAX_RADIUS * w, 1F);
            float general = p[4] * DOF_GENERAL_RADIUS * h;

            float[] u0 = {p[0], p[1], p[2], maxRadius};
            float[] u1 = {0.05F, far, depth ? 1F : 0F, general};
            float[] u2 = {p[3], (float) mchorse.bbs_mod.camera.clips.overwrite.ProCameraClip.SENSOR_HEIGHT_MM, 0F, 0F};

            RenderSystem.setShader(() -> program);
            set(program, "Size", w, h);
            set(program, "U0", u0);
            set(program, "U1", u1);
            set(program, "U2", u2);

            dofPass(program, dofCoc, 20, main.getColorAttachment(), depth ? worldDepth.getDepthAttachment() : main.getColorAttachment(), 0F, 0F);

            dofPass(program, dofUp, 21, dofCoc.getColorAttachment(), dofCoc.getColorAttachment(), 0F, 1F);
            dofPass(program, dofLeft, 21, dofCoc.getColorAttachment(), dofCoc.getColorAttachment(), -0.8660254F, -0.5F);

            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);
            dofPass(program, null, 22, dofUp.getColorAttachment(), dofLeft.getColorAttachment(), 0F, 0F);
        }
        catch (Throwable e)
        {
            dofFailed = true;

            System.err.println("[BBS] Depth of field failed and is switched off for this session:");
            e.printStackTrace();
        }
    }

    private static void dofPass(ShaderProgram program, SimpleFramebuffer target, int mode, int first, int second, float dirX, float dirY)
    {
        Framebuffer size = MinecraftClient.getInstance().getFramebuffer();

        if (target != null)
        {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target.fbo);
        }

        GlStateManager._viewport(0, 0, size.textureWidth, size.textureHeight);

        RenderSystem.setShaderTexture(0, first);
        RenderSystem.setShaderTexture(1, second);

        set(program, "Mode", mode);
        set(program, "U3", dirX, dirY, DOF_TAPS, 0F);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    private static void set(ShaderProgram program, String name, Matrix4f matrix)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(matrix);
        }
    }

    private static void set(ShaderProgram program, String name, float... values)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(values);
        }
    }
}
