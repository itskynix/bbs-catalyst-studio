package mchorse.bbs_mod.film;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.film.markers.SceneMarkers.Marker;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.Bufs;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class SceneMarkerRenderer
{
    private static final int SEGMENTS = 64;
    private static final float[] X = new float[SEGMENTS + 1];
    private static final float[] Z = new float[SEGMENTS + 1];

    static
    {
        for (int i = 0; i <= SEGMENTS; i++)
        {
            double angle = i * Math.PI * 2D / SEGMENTS;
            X[i] = (float) Math.cos(angle);
            Z[i] = (float) Math.sin(angle);
        }
    }

    public static void recording(WorldRenderContext context, Film film)
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        if (panel == null || panel.replayEditor.sceneMarkers.showsGuides())
        {
            draw(context, film, null, true);
        }
    }

    public static void editor(WorldRenderContext context, UIFilmPanel panel)
    {
        if (BBSModClient.getFilms().getRecorder() == null && panel.replayEditor.isVisible() && panel.replayEditor.sceneMarkers.showsGuides())
        {
            draw(context, panel.getData(), panel.replayEditor.sceneMarkers.selectedMarker(), false);
        }
    }

    private static void draw(WorldRenderContext context, Film film, Marker selected, boolean labels)
    {
        if (film == null || film.sceneMarkers.getList().isEmpty() || context.matrixStack() == null
            || FormPortals.isPassActive() || BBSRendering.isIrisShadowPass() || BBSModClient.getVideoRecorder().isRecording())
        {
            return;
        }

        MatrixStack stack = context.matrixStack();
        Vec3d camera = context.camera().getPos();
        float time = (Util.getMeasuringTimeMs() % 12000L) * (float) (Math.PI / 2000D);
        float pulse = (float) Math.sin(time * 2F);
        BufferBuilder buffer = null;
        Matrix4f matrix = new Matrix4f();

        for (Marker mark : film.sceneMarkers.getList())
        {
            double x = mark.x.get() - camera.x;
            double y = mark.y.get() - camera.y;
            double z = mark.z.get() - camera.z;
            if (x * x + y * y + z * z > 192D * 192D)
            {
                continue;
            }

            if (buffer == null)
            {
                buffer = Bufs.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
            }

            matrix.set(stack.peek().getPositionMatrix()).translate((float) x, (float) y + 0.018F, (float) z);
            int rgb = mark.color.get();
            boolean active = mark == selected;
            band(buffer, matrix, rgb, 0F, 0.38F, 0F, 0F, 8, 65, false);
            band(buffer, matrix, rgb, 0.38F, 0.414F, 0F, 0F, 255, 225, false);
            band(buffer, matrix, rgb, 0.41F, 0.41F, 0F, (active ? 0.36F : 0.22F) + pulse * 0.04F, 110, 0, false);
            band(buffer, matrix, rgb, 0F, 0.065F, 0.004F, 0.004F, 255, 160, false);
            matrix.rotateY(time);
            band(buffer, matrix, active ? 0xffffff : rgb, 0.45F, active ? 0.495F : 0.475F, 0.008F, 0.008F, 245, 200, true);
        }

        if (buffer == null)
        {
            return;
        }

        RenderSystem.enableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.depthMask(false);
        try
        {
            RenderSystem.setShader(GameRenderer::getPositionColorProgram);
            Bufs.draw(buffer);
        }
        finally
        {
            RenderSystem.depthMask(true);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        }

        if (labels)
        {
            names(stack, camera, film);
        }
    }

    private static void band(BufferBuilder buffer, Matrix4f matrix, int rgb, float inner, float outer, float bottom, float top, int a, int b, boolean segmented)
    {
        for (int i = 0; i < SEGMENTS; i++)
        {
            if (segmented && i % 16 >= 10)
            {
                continue;
            }

            vertex(buffer, matrix, i, inner, bottom, rgb, a);
            vertex(buffer, matrix, i + 1, inner, bottom, rgb, a);
            vertex(buffer, matrix, i + 1, outer, top, rgb, b);
            vertex(buffer, matrix, i, outer, top, rgb, b);
        }
    }

    private static void vertex(BufferBuilder buffer, Matrix4f matrix, int i, float radius, float y, int rgb, int alpha)
    {
        buffer.vertex(matrix, X[i] * radius, y, Z[i] * radius).color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, alpha)/*$ nx*/.next()/**/;
    }

    private static void names(MatrixStack stack, Vec3d camera, Film film)
    {
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer font = client.textRenderer;
        VertexConsumerProvider.Immediate consumers = client.getBufferBuilders().getEntityVertexConsumers();

        for (Marker mark : film.sceneMarkers.getList())
        {
            double distance = camera.distanceTo(new Vec3d(mark.x.get(), mark.y.get(), mark.z.get()));
            if (distance > 48D || distance < 1D)
            {
                continue;
            }

            String text = mark.title.get();
            float scale = (float) Math.max(0.014D, distance * 0.0018D);
            stack.push();
            stack.translate(mark.x.get() - camera.x, mark.y.get() - camera.y + 0.38D + scale * 5F, mark.z.get() - camera.z);
            stack.multiply(client.getEntityRenderDispatcher().getRotation());
            stack.scale(-scale, -scale, scale);
            font.draw(text, -font.getWidth(text) / 2F, -4F, 0xff000000 | mark.color.get(), false, stack.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.NORMAL, 0xc009151e, LightmapTextureManager.MAX_LIGHT_COORDINATE);
            stack.pop();
        }

        consumers.draw();
    }
}
