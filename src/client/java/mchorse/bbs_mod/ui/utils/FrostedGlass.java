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
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

/**
 * The frosted pane under a see-through window of the Glass Aero theme: what is behind the window,
 * lightly blurred everywhere, and inside a soft circle round the pointer blurred much further, veiled
 * and grained, fading out towards the circle's edge. The window's own tint and content are drawn
 * over it, so everything on the window stays sharp.
 *
 * <p>The picture behind is copied at the moment the pane is drawn, so a window over another one
 * frosts the one below it. Turned off together with the interface blur setting; draws nothing when
 * the shader could not be built or the interface is not going into the game's own framebuffer.</p>
 */
public final class FrostedGlass
{
    /** How far round the pointer the thicker frost reaches, in interface units */
    private static final float FOCUS = 96F;

    /** Half, quarter and eighth of the screen: each step a linear copy of the one before */
    private static final Framebuffer[] LEVELS = new Framebuffer[3];

    private static int width;
    private static int height;
    private static float pointerX = -10000F;
    private static float pointerY = -10000F;
    private static boolean broken;

    private FrostedGlass()
    {}

    /** Where the pointer is this frame, in the coordinates the windows are drawn in */
    public static void pointer(float x, float y)
    {
        pointerX = x;
        pointerY = y;
    }

    /** Whether the pane was drawn; when not, the caller keeps its ground solid enough to read */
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

        /* Whatever is still waiting in a batch belongs under the pane */
        batcher.flush();

        if (!capture(main))
        {
            return false;
        }

        Matrix4f matrix = batcher.getContext().getMatrices().peek().getPositionMatrix();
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

        /* The texture coordinates carry the position itself: the shader shapes the pane from it */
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

    /** Copy the screen down the chain; leaves main bound as it found it */
    private static boolean capture(Framebuffer main)
    {
        /* A scissor left on by the interface would cut the copies */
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

            for (Framebuffer target : LEVELS)
            {
                GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, source.fbo);
                GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, target.fbo);
                GL30.glBlitFramebuffer(0, 0, source.textureWidth, source.textureHeight, 0, 0, target.textureWidth, target.textureHeight, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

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

    private static void rebuild(Framebuffer main)
    {
        /* A new framebuffer clears itself, which moves the viewport */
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
