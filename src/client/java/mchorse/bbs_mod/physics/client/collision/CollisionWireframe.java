package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.graphics.Draw;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.systems.RenderSystem;

public final class CollisionWireframe
{
    private static final int SEGMENTS = 24;

    private static final float BASE_THICKNESS = 1F / 288F;

    private static final float MIN_THICKNESS = 0.0006F;

    private CollisionWireframe()
    {}

    public static void draw(MatrixStack stack, CollisionShapes.SubShape shape, float red, float green, float blue, float alpha)
    {
        draw(stack, shape.kind(), shape.half(), shape.surface(), red, green, blue, alpha);
    }

    public static void draw(MatrixStack stack, CollisionKind kind, Vector3f half, float red, float green, float blue, float alpha)
    {
        draw(stack, kind, half, 0F, red, green, blue, alpha);
    }

    public static void draw(MatrixStack stack, CollisionKind kind, Vector3f half, float surface, float red, float green, float blue, float alpha)
    {
        switch (kind)
        {
            case BOX -> box(stack, half, surface, red, green, blue, alpha);
            case SPHERE -> sphere(stack, half.x, red, green, blue, alpha);
            case CAPSULE -> capsule(stack, half.x, half.y, red, green, blue, alpha);
            case CYLINDER -> cylinder(stack, half.x, half.y, red, green, blue, alpha);
        }
    }

    public static void box(MatrixStack stack, Vector3f half, float surface, float red, float green, float blue, float alpha)
    {
        boolean flatten = BBSPhysicsSettings.debugFlatPlates == null || BBSPhysicsSettings.debugFlatPlates.get();
        int flat = flatten ? flatAxis(half) : -1;

        if (flat >= 0)
        {
            plate(stack, half, flat, surface, red, green, blue, alpha);

            return;
        }

        float t = thickness(half);

        float x1 = -half.x;
        float y1 = -half.y;
        float z1 = -half.z;
        float x2 = half.x;
        float y2 = half.y;
        float z2 = half.z;

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        Draw.fillBox(builder, stack, x1 - t, y1 - t, z1 - t, x1 + t, y2 + t, z1 + t, red, green, blue, alpha);
        Draw.fillBox(builder, stack, x2 - t, y1 - t, z1 - t, x2 + t, y2 + t, z1 + t, red, green, blue, alpha);
        Draw.fillBox(builder, stack, x1 - t, y1 - t, z2 - t, x1 + t, y2 + t, z2 + t, red, green, blue, alpha);
        Draw.fillBox(builder, stack, x2 - t, y1 - t, z2 - t, x2 + t, y2 + t, z2 + t, red, green, blue, alpha);

        for (float y : new float[] {y1, y2})
        {
            Draw.fillBox(builder, stack, x1 - t, y - t, z1 - t, x2 + t, y + t, z1 + t, red, green, blue, alpha);
            Draw.fillBox(builder, stack, x1 - t, y - t, z2 - t, x2 + t, y + t, z2 + t, red, green, blue, alpha);
            Draw.fillBox(builder, stack, x1 - t, y - t, z1 - t, x1 + t, y + t, z2 + t, red, green, blue, alpha);
            Draw.fillBox(builder, stack, x2 - t, y - t, z1 - t, x2 + t, y + t, z2 + t, red, green, blue, alpha);
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    private static int flatAxis(Vector3f half)
    {
        float limit = 1F / CollisionShapes.PIXELS / 2F;

        if (half.x <= limit && half.x <= half.y && half.x <= half.z) return 0;
        if (half.y <= limit && half.y <= half.x && half.y <= half.z) return 1;
        if (half.z <= limit) return 2;

        return -1;
    }

    private static void plate(MatrixStack stack, Vector3f half, int axis, float surface, float red, float green, float blue, float alpha)
    {
        float scale = BBSPhysicsSettings.debugLineWidth == null ? 1F : BBSPhysicsSettings.debugLineWidth.get();
        float t = Math.max(BASE_THICKNESS * scale, MIN_THICKNESS);
        int u = axis == 0 ? 1 : 0;
        int v = axis == 2 ? 1 : 2;
        float hu = half.get(u);
        float hv = half.get(v);
        float at = Math.signum(surface) * half.get(axis);

        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        bar(builder, stack, axis, u, v, -hu - t, hu + t, -hv - t, -hv + t, at, red, green, blue, alpha);
        bar(builder, stack, axis, u, v, -hu - t, hu + t, hv - t, hv + t, at, red, green, blue, alpha);
        bar(builder, stack, axis, u, v, -hu - t, -hu + t, -hv - t, hv + t, at, red, green, blue, alpha);
        bar(builder, stack, axis, u, v, hu - t, hu + t, -hv - t, hv + t, at, red, green, blue, alpha);

        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    private static void bar(BufferBuilder builder, MatrixStack stack, int axis, int u, int v, float u1, float u2, float v1, float v2, float at, float red, float green, float blue, float alpha)
    {
        float[] min = new float[3];
        float[] max = new float[3];

        min[u] = u1;
        max[u] = u2;
        min[v] = v1;
        max[v] = v2;
        min[axis] = at - MIN_THICKNESS;
        max[axis] = at + MIN_THICKNESS;

        Draw.fillBox(builder, stack, min[0], min[1], min[2], max[0], max[1], max[2], red, green, blue, alpha);
    }

    private static float thickness(Vector3f half)
    {
        float scale = BBSPhysicsSettings.debugLineWidth == null ? 1F : BBSPhysicsSettings.debugLineWidth.get();
        float smallest = Math.min(half.x, Math.min(half.y, half.z));

        return Math.max(Math.min(BASE_THICKNESS * scale, smallest / 3F), MIN_THICKNESS);
    }

    private static void sphere(MatrixStack stack, float radius, float red, float green, float blue, float alpha)
    {
        BufferBuilder builder = begin();

        ring(builder, stack, Axis.Y, radius, 0F, red, green, blue, alpha);
        ring(builder, stack, Axis.X, radius, 0F, red, green, blue, alpha);
        ring(builder, stack, Axis.Z, radius, 0F, red, green, blue, alpha);

        end(builder);
    }

    private static void cylinder(MatrixStack stack, float radius, float halfHeight, float red, float green, float blue, float alpha)
    {
        BufferBuilder builder = begin();

        ring(builder, stack, Axis.Y, radius, -halfHeight, red, green, blue, alpha);
        ring(builder, stack, Axis.Y, radius, halfHeight, red, green, blue, alpha);
        rails(builder, stack, radius, -halfHeight, halfHeight, red, green, blue, alpha);

        end(builder);
    }

    private static void capsule(MatrixStack stack, float radius, float halfHeight, float red, float green, float blue, float alpha)
    {
        BufferBuilder builder = begin();

        ring(builder, stack, Axis.Y, radius, -halfHeight, red, green, blue, alpha);
        ring(builder, stack, Axis.Y, radius, halfHeight, red, green, blue, alpha);
        rails(builder, stack, radius, -halfHeight, halfHeight, red, green, blue, alpha);

        cap(builder, stack, radius, halfHeight, 1F, red, green, blue, alpha);
        cap(builder, stack, radius, -halfHeight, -1F, red, green, blue, alpha);

        end(builder);
    }

    private static void cap(BufferBuilder builder, MatrixStack stack, float radius, float centre, float direction, float red, float green, float blue, float alpha)
    {
        for (int i = 0; i < SEGMENTS / 2; i++)
        {
            double a = Math.PI * i / (SEGMENTS / 2D);
            double b = Math.PI * (i + 1) / (SEGMENTS / 2D);

            float ax = (float) Math.cos(a) * radius;
            float ay = (float) Math.sin(a) * radius * direction;
            float bx = (float) Math.cos(b) * radius;
            float by = (float) Math.sin(b) * radius * direction;

            line(builder, stack, ax, centre + ay, 0F, bx, centre + by, 0F, red, green, blue, alpha);
            line(builder, stack, 0F, centre + ay, ax, 0F, centre + by, bx, red, green, blue, alpha);
        }
    }

    private static void rails(BufferBuilder builder, MatrixStack stack, float radius, float bottom, float top, float red, float green, float blue, float alpha)
    {
        line(builder, stack, radius, bottom, 0F, radius, top, 0F, red, green, blue, alpha);
        line(builder, stack, -radius, bottom, 0F, -radius, top, 0F, red, green, blue, alpha);
        line(builder, stack, 0F, bottom, radius, 0F, top, radius, red, green, blue, alpha);
        line(builder, stack, 0F, bottom, -radius, 0F, top, -radius, red, green, blue, alpha);
    }

    private enum Axis
    {
        X, Y, Z
    }

    private static void ring(BufferBuilder builder, MatrixStack stack, Axis axis, float radius, float offset, float red, float green, float blue, float alpha)
    {
        float previousU = radius;
        float previousV = 0F;

        for (int i = 1; i <= SEGMENTS; i++)
        {
            double angle = Math.PI * 2D * i / SEGMENTS;
            float u = (float) Math.cos(angle) * radius;
            float v = (float) Math.sin(angle) * radius;

            switch (axis)
            {
                case X -> line(builder, stack, offset, previousU, previousV, offset, u, v, red, green, blue, alpha);
                case Y -> line(builder, stack, previousU, offset, previousV, u, offset, v, red, green, blue, alpha);
                case Z -> line(builder, stack, previousU, previousV, offset, u, v, offset, red, green, blue, alpha);
            }

            previousU = u;
            previousV = v;
        }
    }

    public static void line(BufferBuilder builder, MatrixStack stack, float x1, float y1, float z1, float x2, float y2, float z2, float red, float green, float blue, float alpha)
    {
        if (x1 == x2 && y1 == y2 && z1 == z2)
        {
            return;
        }

        float dx = x2 - x1;
        float dy = y2 - y1;
        float dz = z2 - z1;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float halfWidth = lineThickness() / 2F;

        stack.push();
        stack.translate(x1, y1, z1);
        stack.multiply(new Quaternionf().rotationTo(0F, 0F, 1F, dx / length, dy / length, dz / length));
        Draw.fillBox(builder, stack, -halfWidth, -halfWidth, -halfWidth,
            halfWidth, halfWidth, length + halfWidth, red, green, blue, alpha);
        stack.pop();
    }

    private static BufferBuilder begin()
    {
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        builder.begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        return builder;
    }

    private static void end(BufferBuilder builder)
    {
        BufferRenderer.drawWithGlobalProgram(builder.end());
    }

    private static float lineThickness()
    {
        float scale = BBSPhysicsSettings.debugLineWidth == null ? 1F : BBSPhysicsSettings.debugLineWidth.get();

        return 2F * Math.max(BASE_THICKNESS * scale, MIN_THICKNESS);
    }
}
