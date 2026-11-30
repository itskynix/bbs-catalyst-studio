package mchorse.bbs_mod.recap;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.overwrite.DollyClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.clips.overwrite.PathClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;

/**
 * The camera clips drawn into the stage, for the editor only: each clip's way through the world in
 * the colour the timeline gives its kind, its keys as small boxes, and a boxed label with its name
 * and its keys' numbers. The clip under the cursor is drawn full and shows where its camera is at
 * the cursor, and a key picked in its keyframes is marked. Nothing of it is drawn into a video.
 *
 * <p>Nothing is drawn right in front of the camera, so a way the picture is taken along, or flown
 * onto, never covers the view.</p>
 */
public final class RecapPathPreview
{
    private static final int MAX_SEGMENTS = 240;
    /* What lies nearer the camera than this would fill the view */
    private static final double NEAR = 1.75D;

    /* The key picked in the picked clip's keyframes, as the editor says each frame */
    private static Clip markedClip;
    private static float markedTick;

    private RecapPathPreview()
    {}

    public static void mark(Clip clip, float tick)
    {
        markedClip = clip;
        markedTick = tick;
    }

    /** One clip's way: the points of its line, and the moments of its keys on it. */
    private static final class Way
    {
        private final List<Vec3d> line = new ArrayList<>();
        private final List<Vec3d> keys = new ArrayList<>();
        private Vec3d now;
        private Vec3d marked;
        private int color;
        private String name;
        private boolean active;
    }

    public static void render(WorldRenderContext context)
    {
        RecapRecord record = RecapScene.getRecord();

        if (record == null || context.matrixStack() == null || !record.isOn(RecapOption.CAMERA_PATHS)
            || BBSModClient.getVideoRecorder().isRecording() || RecapScene.isElsewhere())
        {
            return;
        }

        float time = RecapScene.time();
        boolean flying = RecapScene.isFlown();
        List<Way> ways = new ArrayList<>();

        for (Clip clip : record.clips.get())
        {
            boolean active = time >= clip.tick.get() && time < clip.tick.get() + clip.duration.get();

            if (!clip.enabled.get() || !(clip instanceof CameraClip))
            {
                continue;
            }

            Way way = wayOf(record, (CameraClip) clip, time, active);

            if (way != null)
            {
                /* In flight the camera is the key being placed: no marker of it in its own way */
                if (flying)
                {
                    way.now = null;
                }

                ways.add(way);
            }
        }

        if (ways.isEmpty())
        {
            return;
        }

        Vec3d camera = context.camera().getPos();

        drawLines(context.matrixStack(), camera, ways);
        drawLabels(context.matrixStack(), camera, ways);
    }

    /** A clip's way, or null for a clip that has none of its own, as one that follows or modifies. */
    private static Way wayOf(RecapRecord record, CameraClip clip, float time, boolean active)
    {
        int duration = Math.max(1, clip.duration.get());
        TreeSet<Integer> keys = new TreeSet<>();
        boolean moves;

        if (clip instanceof KeyframeClip keyframes)
        {
            /* An additive clip has no place of its own: it moves whatever is underneath */
            if (keyframes.additive.get() || keyframes.x.isEmpty() || keyframes.y.isEmpty() || keyframes.z.isEmpty())
            {
                return null;
            }

            for (KeyframeChannel<Double> channel : List.of(keyframes.x, keyframes.y, keyframes.z))
            {
                for (Keyframe<Double> key : channel.getKeyframes())
                {
                    keys.add(Math.max(0, Math.min(duration, Math.round(key.getTick()))));
                }
            }

            moves = true;
        }
        else if (clip instanceof PathClip path)
        {
            if (path.size() == 0)
            {
                return null;
            }

            for (int i = 0; i < path.size(); i++)
            {
                keys.add(path.size() == 1 ? 0 : Math.round(i * (duration - 1F) / (path.size() - 1)));
            }

            moves = path.size() > 1;
        }
        else if (clip instanceof DollyClip)
        {
            keys.add(0);
            keys.add(duration);
            moves = true;
        }
        else if (clip instanceof IdleClip)
        {
            keys.add(0);
            moves = false;
        }
        else
        {
            return null;
        }

        CameraClipContext camera = new CameraClipContext();

        camera.clips = record.clips;

        Way way = new Way();

        if (moves)
        {
            int segments = Math.min(MAX_SEGMENTS, duration);

            for (int i = 0; i <= segments; i++)
            {
                way.line.add(sample(camera, clip, duration * (float) i / segments));
            }
        }

        for (int key : keys)
        {
            way.keys.add(sample(camera, clip, key));
        }

        if (active)
        {
            way.now = sample(camera, clip, time - clip.tick.get());
        }

        if (clip == markedClip)
        {
            way.marked = sample(camera, clip, Math.max(0F, Math.min(duration, markedTick)));
        }

        mchorse.bbs_mod.utils.factory.IFactory<Clip, mchorse.bbs_mod.camera.clips.ClipFactoryData> factory = RecapClips.factory();
        mchorse.bbs_mod.resources.Link type = factory.getType(clip);
        mchorse.bbs_mod.camera.clips.ClipFactoryData data = factory.getData(clip);

        way.color = data == null ? 0xffffff : data.color & 0xffffff;
        way.name = !clip.title.get().isEmpty() ? clip.title.get() : UIKeys.C_CLIP.get(type.toString()).get();
        way.active = active;

        return way;
    }

    private static Vec3d sample(CameraClipContext context, CameraClip clip, float relative)
    {
        Position position = new Position();
        int whole = (int) Math.floor(relative);

        context.clipData.clear();
        context.setup(clip.tick.get() + whole, relative - whole);
        context.relativeTick = whole;
        clip.apply(context, position);

        Point point = position.point;

        return new Vec3d(point.x, point.y, point.z);
    }

    private static void drawLines(MatrixStack stack, Vec3d camera, List<Way> ways)
    {
        Matrix4f matrix = stack.peek().getPositionMatrix();
        BufferBuilder builder = Tessellator.getInstance().getBuffer();

        RenderSystem.setShader(GameRenderer::getPositionColorProgram);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.disableCull();
        builder.begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);

        for (Way way : ways)
        {
            int alpha = way.active ? 255 : 150;

            for (int i = 1; i < way.line.size(); i++)
            {
                ribbon(builder, matrix, way.line.get(i - 1).subtract(camera), way.line.get(i).subtract(camera), way.color, alpha);
            }

            for (Vec3d key : way.keys)
            {
                box(builder, matrix, key.subtract(camera), 0.07D, way.color, alpha);
            }

            if (way.now != null)
            {
                box(builder, matrix, way.now.subtract(camera), 0.11D, 0xffffff, 255);
            }

            if (way.marked != null)
            {
                box(builder, matrix, way.marked.subtract(camera), 0.14D, 0xffe14d, 255);
            }
        }

        BufferRenderer.drawWithGlobalProgram(builder.end());
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    /** A strip between two points, turned to face the camera, a little wider the further it is. */
    private static void ribbon(BufferBuilder builder, Matrix4f matrix, Vec3d a, Vec3d b, int color, int alpha)
    {
        if (a.length() < NEAR || b.length() < NEAR)
        {
            return;
        }

        Vec3d along = b.subtract(a);
        Vec3d side = along.crossProduct(a.add(b));

        if (side.lengthSquared() < 1.0E-9D)
        {
            return;
        }

        side = side.normalize();

        Vec3d left = side.multiply(0.006D + a.length() * 0.0012D);
        Vec3d right = side.multiply(0.006D + b.length() * 0.0012D);

        vertex(builder, matrix, a.add(left), color, alpha);
        vertex(builder, matrix, a.subtract(left), color, alpha);
        vertex(builder, matrix, b.subtract(right), color, alpha);
        vertex(builder, matrix, b.add(right), color, alpha);
    }

    private static void box(BufferBuilder builder, Matrix4f matrix, Vec3d at, double size, int color, int alpha)
    {
        if (at.length() < NEAR)
        {
            return;
        }

        double s = size * Math.max(1D, at.length() / 10D) / 2D;
        double[][] corners = new double[8][];

        for (int i = 0; i < 8; i++)
        {
            corners[i] = new double[] {(i & 1) == 0 ? -s : s, (i & 2) == 0 ? -s : s, (i & 4) == 0 ? -s : s};
        }

        int[][] faces = {{0, 1, 3, 2}, {4, 6, 7, 5}, {0, 4, 5, 1}, {2, 3, 7, 6}, {0, 2, 6, 4}, {1, 5, 7, 3}};

        for (int[] face : faces)
        {
            for (int corner : face)
            {
                vertex(builder, matrix, at.add(corners[corner][0], corners[corner][1], corners[corner][2]), color, alpha);
            }
        }
    }

    private static void vertex(BufferBuilder builder, Matrix4f matrix, Vec3d at, int color, int alpha)
    {
        builder.vertex(matrix, (float) at.x, (float) at.y, (float) at.z).color(color >> 16 & 255, color >> 8 & 255, color & 255, alpha).next();
    }

    private static void drawLabels(MatrixStack stack, Vec3d camera, List<Way> ways)
    {
        MinecraftClient mc = MinecraftClient.getInstance();
        VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();

        for (Way way : ways)
        {
            label(mc, stack, consumers, way.keys.get(0).subtract(camera), way.name, way, 0.3D);

            for (int i = 1; i < way.keys.size(); i++)
            {
                label(mc, stack, consumers, way.keys.get(i).subtract(camera), "#" + (i + 1), way, 0.18D);
            }
        }

        consumers.draw();
    }

    /** A line of text on a box of the clip's colour, facing the camera, of about one size on screen. */
    private static void label(MinecraftClient mc, MatrixStack stack, VertexConsumerProvider consumers, Vec3d at, String text, Way way, double lift)
    {
        double distance = at.length();

        if (distance > 192D || distance < NEAR)
        {
            return;
        }

        TextRenderer font = mc.textRenderer;
        float scale = (float) (0.016D * Math.max(0.6D, distance / 8D));
        int background = (way.active ? 0xe0 : 0x90) << 24 | darker(way.color);

        stack.push();
        stack.translate(at.x, at.y + lift * Math.max(1D, distance / 10D), at.z);
        stack.multiply(mc.getEntityRenderDispatcher().getRotation());
        stack.scale(-scale, -scale, scale);
        font.draw(text, -font.getWidth(text) / 2F, -4F, 0xffffffff, false, stack.peek().getPositionMatrix(), consumers, TextRenderer.TextLayerType.SEE_THROUGH, background, LightmapTextureManager.MAX_LIGHT_COORDINATE);
        stack.pop();
    }

    /** Dark enough for white text to read on it. */
    private static int darker(int color)
    {
        return (color >> 16 & 255) / 2 << 16 | (color >> 8 & 255) / 2 << 8 | (color & 255) / 2;
    }
}
