package mchorse.bbs_mod.videodance;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.utils.Bufs;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import org.joml.Matrix4f;

public class DanceDraw
{
    private final BufferBuilder builder;
    private final Matrix4f matrix;

    private DanceDraw(UIContext context)
    {
        context.batcher.flush();
        this.matrix = context.batcher.getContext().getMatrices().peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        this.builder = Bufs.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);
    }

    public static DanceDraw begin(UIContext context)
    {
        return new DanceDraw(context);
    }

    public void end()
    {
        Bufs.draw(this.builder);
        RenderSystem.enableCull();
    }

    private void vertex(float x, float y, int color)
    {
        this.builder.vertex(this.matrix, x, y, 0F).color((color >> 16 & 0xFF) / 255F, (color >> 8 & 0xFF) / 255F, (color & 0xFF) / 255F, (color >>> 24) / 255F)/*$ nx*/.next()/**/;
    }

    private void triangle(float ax, float ay, float bx, float by, float cx, float cy, int color)
    {
        this.vertex(ax, ay, color);
        this.vertex(bx, by, color);
        this.vertex(cx, cy, color);
    }

    public void line(float x1, float y1, float x2, float y2, float width, int color)
    {
        float dx = x2 - x1;
        float dy = y2 - y1;
        float length = (float) Math.sqrt(dx * dx + dy * dy);

        if (length < 0.01F)
        {
            return;
        }

        float nx = -dy / length * width / 2F;
        float ny = dx / length * width / 2F;

        this.triangle(x1 + nx, y1 + ny, x2 + nx, y2 + ny, x2 - nx, y2 - ny, color);
        this.triangle(x1 + nx, y1 + ny, x2 - nx, y2 - ny, x1 - nx, y1 - ny, color);
    }

    public void circle(float x, float y, float radius, int color)
    {
        this.arc(x, y, 0F, radius, 0F, 360F, color, color);
    }

    public void arc(float x, float y, float inner, float outer, float from, float sweep, int first, int last)
    {
        int steps = Math.max(8, (int) (Math.abs(sweep) / 6F));

        for (int i = 0; i < steps; i++)
        {
            double a = Math.toRadians(from + sweep * i / steps);
            double b = Math.toRadians(from + sweep * (i + 1) / steps);
            int color = mix(first, last, i / (float) steps);
            int next = mix(first, last, (i + 1) / (float) steps);
            float ax = (float) Math.cos(a);
            float ay = (float) Math.sin(a);
            float bx = (float) Math.cos(b);
            float by = (float) Math.sin(b);

            this.vertex(x + ax * inner, y + ay * inner, color);
            this.vertex(x + ax * outer, y + ay * outer, color);
            this.vertex(x + bx * outer, y + by * outer, next);
            this.vertex(x + ax * inner, y + ay * inner, color);
            this.vertex(x + bx * outer, y + by * outer, next);
            this.vertex(x + bx * inner, y + by * inner, next);
        }
    }

    public static int mix(int a, int b, float x)
    {
        int result = 0;

        for (int shift = 0; shift < 32; shift += 8)
        {
            int from = a >>> shift & 0xFF;
            int to = b >>> shift & 0xFF;

            result |= (int) (from + (to - from) * x) << shift;
        }

        return result;
    }
}
