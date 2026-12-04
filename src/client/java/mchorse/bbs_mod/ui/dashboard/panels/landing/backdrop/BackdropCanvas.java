package mchorse.bbs_mod.ui.dashboard.panels.landing.backdrop;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.Bufs;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.colors.Oklab;
import mchorse.bbs_mod.utils.profiler.BBSProfiler;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

public class BackdropCanvas
{
    private static final int GLOW_SEGMENTS = 40;

    private static final float[] COS = new float[GLOW_SEGMENTS + 1];
    private static final float[] SIN = new float[GLOW_SEGMENTS + 1];

    static
    {
        for (int i = 0; i <= GLOW_SEGMENTS; i++)
        {
            double angle = i / (double) GLOW_SEGMENTS * Math.PI * 2;

            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    private final Oklab oklab = new Oklab();

    private Matrix4f matrix;
    private BufferBuilder builder;
    private boolean additive;
    private int vertices;

    public void begin(UIContext context, boolean additive)
    {
        context.batcher.flush();

        this.matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();
        this.additive = additive;
        this.vertices = 0;
        this.builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    public void end()
    {
        if (this.builder == null)
        {
            return;
        }

        if (this.vertices == 0)
        {
            this.tri(0, 0, 0, 0, 0, 0, 0, 0, 0);
        }

        RenderSystem.enableBlend();

        if (this.additive)
        {
            RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        }

        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        BBSProfiler.count(BBSProfiler.Section.UI_DRAW_CALLS);
        Bufs.draw(this.builder);
        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();

        this.builder = null;
    }

    public void vertex(float x, float y, int color)
    {
        this.builder.vertex(this.matrix, x, y, 0F).color(color)/*$ nx*/.next()/**/;
        this.vertices += 1;
    }

    public void tri(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3)
    {
        this.vertex(x1, y1, c1);
        this.vertex(x2, y2, c2);
        this.vertex(x3, y3, c3);
    }

    public void quad(float x1, float y1, int c1, float x2, float y2, int c2, float x3, float y3, int c3, float x4, float y4, int c4)
    {
        this.tri(x1, y1, c1, x2, y2, c2, x3, y3, c3);
        this.tri(x1, y1, c1, x3, y3, c3, x4, y4, c4);
    }

    public void rect(float x1, float y1, float x2, float y2, int top, int bottom)
    {
        this.quad(x1, y1, top, x2, y1, top, x2, y2, bottom, x1, y2, bottom);
    }

    public void rect(float x1, float y1, float x2, float y2, int color)
    {
        this.rect(x1, y1, x2, y2, color, color);
    }

    public void line(float x1, float y1, float x2, float y2, float width, int color)
    {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);

        if (length < 0.001F)
        {
            return;
        }

        float nx = -dy / length * width / 2F;
        float ny = dx / length * width / 2F;

        this.quad(x1 + nx, y1 + ny, color, x2 + nx, y2 + ny, color, x2 - nx, y2 - ny, color, x1 - nx, y1 - ny, color);
    }

    public void glow(float x, float y, float rx, float ry, int rgb, float alpha)
    {
        if (alpha <= 0.002F || rx <= 0F || ry <= 0F)
        {
            return;
        }

        int center = argb(rgb, alpha);
        int rim = argb(rgb, 0F);

        for (int i = 0; i < GLOW_SEGMENTS; i++)
        {
            this.tri(x, y, center, x + COS[i] * rx, y + SIN[i] * ry, rim, x + COS[i + 1] * rx, y + SIN[i + 1] * ry, rim);
        }
    }

    public int turnHue(int rgb, float degrees)
    {
        if (degrees == 0F)
        {
            return rgb & Colors.RGB;
        }

        this.oklab.set(rgb);

        double angle = Math.toRadians(degrees);
        float a = this.oklab.a;
        float b = this.oklab.b;

        this.oklab.a = (float) (a * Math.cos(angle) - b * Math.sin(angle));
        this.oklab.b = (float) (a * Math.sin(angle) + b * Math.cos(angle));

        return this.oklab.toRGB() & Colors.RGB;
    }

    public static int argb(int rgb, float alpha)
    {
        int a = Math.round(Math.max(0F, Math.min(1F, alpha)) * 255F);

        return (a << 24) | (rgb & Colors.RGB);
    }

    public static float hash(int index, int trait)
    {
        int n = index * 374761393 + trait * 668265263;

        n = (n ^ (n >>> 13)) * 1274126177;
        n ^= n >>> 16;

        return (n & 0xffffff) / (float) 0x1000000;
    }

    public static float wrap(float value, float range)
    {
        float result = value % range;

        return result < 0F ? result + range : result;
    }
}
