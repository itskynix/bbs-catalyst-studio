package mchorse.bbs_mod.ui.utils;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.client.BBSShaders;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

public final class FrostedGlass
{
    private static final float FOCUS = 96F;

    private static final Framebuffer[] LEVELS = new Framebuffer[3];

    private static final int MARGIN = 64;
    private static final int ALIGN = 1 << 3;

    private static final int[] REGION = new int[4];
    private static final Vector4f CORNER = new Vector4f();

    private static int width;
    private static int height;
    private static float pointerX = -10000F;
    private static float pointerY = -10000F;
    private static boolean broken;

    private FrostedGlass()
    {}

    public static void pointer(float x, float y)
    {
        pointerX = x;
        pointerY = y;
    }

    public static boolean paint(Batcher2D batcher, float x1, float y1, float x2, float y2, float radius)
    {
        return paint(batcher, x1, y1, x2, y2, radius, 1F);
    }

    public static boolean paint(Batcher2D batcher, float x1, float y1, float x2, float y2, float radius, float alpha)
    {
        ShaderProgram program = BBSShaders.getFrostedGlassProgram();

        if (broken || program == null || !BBSSettings.interfaceBlur.get() || x2 - x1 < 1F || y2 - y1 < 1F || alpha <= 0F)
        {
            return false;
        }

        Framebuffer main = MinecraftClient.getInstance().getFramebuffer();

        if (main == null || main.fbo != GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING))
        {
            return false;
        }

        batcher.flush();

        Matrix4f matrix = batcher.getContext().getMatrices().peek().getPositionMatrix();

        if (!region(matrix, x1, y1, x2, y2, main) || !capture(main))
        {
            return false;
        }

        Vector3f pointer = new Matrix4f(matrix).invert().transformPosition(new Vector3f(pointerX, pointerY, 0F));

        set(program, "Rect", x1, y1, x2, y2);
        set(program, "Pointer", pointer.x, pointer.y);
        set(program, "FrameSize", main.textureWidth, main.textureHeight);

        GlUniform corner = program.getUniform("Corner");
        GlUniform focus = program.getUniform("Focus");

        if (corner != null)
        {
            corner.set(radius);
        }

        if (focus != null)
        {
            focus.set(FOCUS);
        }

        RenderSystem.setShaderTexture(0, LEVELS[1].getColorAttachment());
        RenderSystem.setShaderTexture(1, LEVELS[2].getColorAttachment());
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(() -> program);

        BufferBuilder builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_TEXTURE_COLOR);

        int color = Colors.setA(Colors.WHITE, Math.min(1F, alpha));

        vertex(builder, matrix, x1, y2, color);
        vertex(builder, matrix, x2, y2, color);
        vertex(builder, matrix, x2, y1, color);
        vertex(builder, matrix, x1, y2, color);
        vertex(builder, matrix, x2, y1, color);
        vertex(builder, matrix, x1, y1, color);

        BBSProfiler.count(BBSProfiler.Section.UI_DRAW_CALLS);
        Bufs.draw(builder);

        return true;
    }

    private static void vertex(BufferBuilder builder, Matrix4f matrix, float x, float y, int color)
    {
        builder.vertex(matrix, x, y, 0F).texture(x, y).color(color)/*$ nx*/.next()/**/;
    }

    private static void set(ShaderProgram program, String name, float a, float b)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(a, b);
        }
    }

    private static void set(ShaderProgram program, String name, float a, float b, float c, float d)
    {
        GlUniform uniform = program.getUniform(name);

        if (uniform != null)
        {
            uniform.set(a, b, c, d);
        }
    }

    private static boolean capture(Framebuffer main)
    {
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        try
        {
            if (scissor)
            {
                GlStateManager._disableScissorTest();
            }

            if (width != main.textureWidth || height != main.textureHeight)
            {
                rebuild(main);
            }

            Framebuffer source = main;

            for (int i = 0; i < LEVELS.length; i++)
            {
                Framebuffer target = LEVELS[i];

                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target.fbo);
                GL30.glBlitFramebuffer(
                    REGION[0] >> i, REGION[1] >> i, edge(REGION[2], main.textureWidth, source.textureWidth, i), edge(REGION[3], main.textureHeight, source.textureHeight, i),
                    REGION[0] >> (i + 1), REGION[1] >> (i + 1), edge(REGION[2], main.textureWidth, target.textureWidth, i + 1), edge(REGION[3], main.textureHeight, target.textureHeight, i + 1),
                    GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR
                );

                source = target;
            }

            return true;
        }
        catch (Exception e)
        {
            e.printStackTrace();
            broken = true;

            return false;
        }
        finally
        {
            GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, main.fbo);

            if (scissor)
            {
                GlStateManager._enableScissorTest();
            }
        }
    }

    private static boolean region(Matrix4f matrix, float x1, float y1, float x2, float y2, Framebuffer main)
    {
        Matrix4f clip = new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).mul(matrix);
        float minX = Float.POSITIVE_INFINITY;
        float minY = Float.POSITIVE_INFINITY;
        float maxX = Float.NEGATIVE_INFINITY;
        float maxY = Float.NEGATIVE_INFINITY;

        for (int i = 0; i < 4; i++)
        {
            CORNER.set(i % 2 == 0 ? x1 : x2, i < 2 ? y1 : y2, 0F, 1F);
            clip.transform(CORNER);

            if (CORNER.w == 0F)
            {
                return fullRegion(main);
            }

            float px = (CORNER.x / CORNER.w * 0.5F + 0.5F) * main.textureWidth;
            float py = (CORNER.y / CORNER.w * 0.5F + 0.5F) * main.textureHeight;

            minX = Math.min(minX, px);
            minY = Math.min(minY, py);
            maxX = Math.max(maxX, px);
            maxY = Math.max(maxY, py);
        }

        if (!Float.isFinite(minX) || !Float.isFinite(minY) || !Float.isFinite(maxX) || !Float.isFinite(maxY))
        {
            return fullRegion(main);
        }

        REGION[0] = snapDown(minX - MARGIN, main.textureWidth);
        REGION[1] = snapDown(minY - MARGIN, main.textureHeight);
        REGION[2] = snapUp(maxX + MARGIN, main.textureWidth);
        REGION[3] = snapUp(maxY + MARGIN, main.textureHeight);

        return REGION[2] > REGION[0] && REGION[3] > REGION[1];
    }

    private static boolean fullRegion(Framebuffer main)
    {
        REGION[0] = 0;
        REGION[1] = 0;
        REGION[2] = main.textureWidth;
        REGION[3] = main.textureHeight;

        return true;
    }

    private static int snapDown(float value, int size)
    {
        int snapped = (int) Math.floor(value / ALIGN) * ALIGN;

        return Math.max(0, Math.min(size, snapped));
    }

    private static int snapUp(float value, int size)
    {
        int snapped = (int) Math.ceil(value / ALIGN) * ALIGN;

        return Math.max(0, Math.min(size, snapped));
    }

    private static int edge(int value, int mainSize, int levelSize, int level)
    {
        return value >= mainSize ? levelSize : Math.min(levelSize, value >> level);
    }

    private static void rebuild(Framebuffer main)
    {
        int[] viewport = new int[4];

        GL11.glGetIntegerv(GL11.GL_VIEWPORT, viewport);

        int w = main.textureWidth;
        int h = main.textureHeight;

        for (int i = 0; i < LEVELS.length; i++)
        {
            if (LEVELS[i] != null)
            {
                LEVELS[i].delete();
            }

            w = Math.max(1, w / 2);
            h = Math.max(1, h / 2);

            LEVELS[i] = new SimpleFramebuffer(w, h, false, MinecraftClient.IS_SYSTEM_MAC);
            LEVELS[i].setTexFilter(GL11.GL_LINEAR);
        }

        width = main.textureWidth;
        height = main.textureHeight;

        GlStateManager._viewport(viewport[0], viewport[1], viewport[2], viewport[3]);
    }
}
