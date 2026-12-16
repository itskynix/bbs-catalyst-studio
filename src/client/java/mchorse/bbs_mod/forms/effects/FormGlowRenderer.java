package mchorse.bbs_mod.forms.effects;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.mixin.client.GlBlendStateAccessor;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.GlBlendState;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public final class FormGlowRenderer
{
    private static SimpleFramebuffer capture;
    private static SimpleFramebuffer blurA;
    private static SimpleFramebuffer blurB;
    private static boolean failed;

    private FormGlowRenderer()
    {}

    public static boolean supported()
    {
        return !failed
            && !BBSRendering.isIrisWorldShadersEnabled()
            && BBSShaders.getFormGlowProgram() != null
            && BBSShaders.getFormGlowAddProgram() != null;
    }

    public static State begin()
    {
        try
        {
            int previous = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
            int[] viewport = new int[4];
            boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
            int srcRgb = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
            int dstRgb = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
            int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
            int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
            int equation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
            boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
            boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
            GlBlendState cache = GlBlendStateAccessor.bbs$getActive();

            GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);

            int w = viewport[2];
            int h = viewport[3];

            if (w <= 0 || h <= 0 || w > 8192 || h > 8192)
            {
                return null;
            }

            capture = ensure(capture, w, h, true);

            if (previous != 0 && hasDepth(previous))
            {
                int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previous);
                GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, capture.fbo);
                GL30.glBlitFramebuffer(viewport[0], viewport[1], viewport[0] + w, viewport[1] + h, 0, 0, w, h, GL11.GL_DEPTH_BUFFER_BIT, GL11.GL_NEAREST);
                GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            }

            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, capture.fbo);
            GlStateManager._viewport(0, 0, w, h);
            GlStateManager._clearColor(0F, 0F, 0F, 0F);
            GlStateManager._clear(GL11.GL_COLOR_BUFFER_BIT, MinecraftClient.IS_SYSTEM_MAC);

            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            return new State(previous, viewport[0], viewport[1], w, h, blend, srcRgb, dstRgb, srcAlpha, dstAlpha, equation, depthTest, depthMask, cache);
        }
        catch (Throwable e)
        {
            fail(e);

            return null;
        }
    }

    public static void end(State state, Color tint, float intensity, float radius, float mix)
    {
        try
        {
            int w = state.w;
            int h = state.h;
            int bw = Math.max(1, w / 2);
            int bh = Math.max(1, h / 2);

            blurA = ensure(blurA, bw, bh, false);
            blurB = ensure(blurB, bw, bh, false);

            RenderSystem.disableDepthTest();
            RenderSystem.disableBlend();

            float step = Math.max(0.5F, radius / 7F);
            ShaderProgram program = BBSShaders.getFormGlowProgram();

            pass(program, capture.getColorAttachment(), blurA.fbo, 0, 0, bw, bh, 0F, intensity, mix, step / w, 0F, tint);
            pass(program, blurA.getColorAttachment(), blurB.fbo, 0, 0, bw, bh, 1F, intensity, mix, 0F, step * 0.5F / bh, tint);

            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SrcFactor.ONE, GlStateManager.DstFactor.ONE);

            pass(BBSShaders.getFormGlowAddProgram(), blurB.getColorAttachment(), state.target, state.x, state.y, w, h, 2F, intensity, mix, 0F, 0F, tint);
        }
        catch (Throwable e)
        {
            fail(e);
        }
        finally
        {
            restore(state);
        }
    }

    public static void abort(State state)
    {
        restore(state);
    }

    private static void restore(State state)
    {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, state.target);
        GlStateManager._viewport(state.x, state.y, state.w, state.h);

        if (state.depthTest)
        {
            RenderSystem.enableDepthTest();
        }
        else
        {
            RenderSystem.disableDepthTest();
        }

        RenderSystem.depthMask(state.depthMask);

        if (state.blend)
        {
            RenderSystem.enableBlend();
        }
        else
        {
            RenderSystem.disableBlend();
        }

        RenderSystem.blendEquation(state.equation);
        RenderSystem.blendFuncSeparate(state.srcRgb, state.dstRgb, state.srcAlpha, state.dstAlpha);

        GlBlendStateAccessor.bbs$setActive(state.cache);
    }

    private static void pass(ShaderProgram program, int texture, int target, int x, int y, int w, int h, float mode, float intensity, float mix, float dx, float dy, Color tint)
    {
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, target);
        GlStateManager._viewport(x, y, w, h);

        RenderSystem.setShader(() -> program);
        RenderSystem.setShaderTexture(0, texture);

        set(program, "Params", mode, intensity, mix, 1F);
        set(program, "Direction", dx, dy);
        set(program, "Tint", tint.r, tint.g, tint.b);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);

        builder.vertex(-1, -1, 0).texture(0F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, -1, 0).texture(1F, 0F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(1, 1, 0).texture(1F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;
        builder.vertex(-1, 1, 0).texture(0F, 1F).color(1F, 1F, 1F, 1F)/*$ nx*/.next()/**/;

        Bufs.draw(builder);
    }

    private static boolean hasDepth(int fbo)
    {
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);

        int type = GL30.glGetFramebufferAttachmentParameteri(GL30.GL_READ_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL30.GL_FRAMEBUFFER_ATTACHMENT_OBJECT_TYPE);

        GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);

        return type != GL11.GL_NONE;
    }

    private static SimpleFramebuffer ensure(SimpleFramebuffer buffer, int w, int h, boolean depth)
    {
        if (buffer == null)
        {
            buffer = new SimpleFramebuffer(w, h, depth, MinecraftClient.IS_SYSTEM_MAC);
            buffer.setTexFilter(GL11.GL_LINEAR);
        }
        else if (buffer.textureWidth != w || buffer.textureHeight != h)
        {
            buffer.resize(w, h, MinecraftClient.IS_SYSTEM_MAC);
        }

        return buffer;
    }

    private static void fail(Throwable e)
    {
        failed = true;

        System.err.println("[BBS] The glow effect failed and is switched off for this session, glows fall back to layered shells:");
        e.printStackTrace();
    }

    private static void set(ShaderProgram program, String name, float... values)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(values);
        }
    }

    public static class State
    {
        public final int target;
        public final int x;
        public final int y;
        public final int w;
        public final int h;
        public final boolean blend;
        public final int srcRgb;
        public final int dstRgb;
        public final int srcAlpha;
        public final int dstAlpha;
        public final int equation;
        public final boolean depthTest;
        public final boolean depthMask;
        public final GlBlendState cache;

        public State(int target, int x, int y, int w, int h, boolean blend, int srcRgb, int dstRgb, int srcAlpha, int dstAlpha, int equation, boolean depthTest, boolean depthMask, GlBlendState cache)
        {
            this.target = target;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.blend = blend;
            this.srcRgb = srcRgb;
            this.dstRgb = dstRgb;
            this.srcAlpha = srcAlpha;
            this.dstAlpha = dstAlpha;
            this.equation = equation;
            this.depthTest = depthTest;
            this.depthMask = depthMask;
            this.cache = cache;
        }
    }
}
