package mchorse.bbs_mod.film;

import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public final class QuadCutter
{
    public static final int VERTEX = 8;
    public static final int U = 4;

    private static final float WALL_SHADE = 0.5F;

    public record Hollow(List<BakedQuad> body, List<BakedQuad> walls)
    {
        public void emit(VertexConsumer consumer, MatrixStack stack, int light, int overlay)
        {
            QuadCutter.emit(this.body, 1F, consumer, stack, light, overlay);
            QuadCutter.emit(this.walls, WALL_SHADE, consumer, stack, light, overlay);
        }
    }

    private QuadCutter()
    {}

    public static Hollow hollow(Map<Direction, BakedQuad> cube, Direction facing, Direction open, float height, float rim, float floor)
    {
        List<BakedQuad> body = new ArrayList<>();
        List<BakedQuad> walls = new ArrayList<>();
        Direction[] sides = OpenableShape.sides(facing);
        float[] from = new float[4];
        float[] to = new float[4];
        float[] rims = new float[4];

        for (int i = 0; i < 4; i++)
        {
            from[i] = edge(cube, sides[i], false);
            to[i] = edge(cube, sides[i], true);
            rims[i] = sides[i] == open ? 0F : rim;
        }

        for (Direction side : Direction.values())
        {
            if (side != facing && side != open)
            {
                body.add(cut(cube.get(side), facing, 0F, height));
            }
        }

        BakedQuad inner = cut(cube.get(facing), facing, 0F, height);

        for (int i = 0; i < 2; i++)
        {
            int opposite = i + 2;

            if (rims[i] > 0F)
            {
                body.add(cut(inner, sides[i], to[i] - rims[i], to[i]));
            }

            if (rims[opposite] > 0F)
            {
                body.add(cut(inner, sides[i], from[i], from[i] + rims[opposite]));
            }

            inner = cut(inner, sides[i], from[i] + rims[opposite], to[i] - rims[i]);
        }

        body.add(cut(inner, facing, floor, floor));

        for (int i = 0; i < 4; i++)
        {
            int opposite = (i + 2) & 3;
            int next = (i + 1) & 3;

            if (sides[opposite] == open)
            {
                continue;
            }

            BakedQuad wall = cut(cube.get(sides[i]), facing, floor, height);

            wall = cut(wall, sides[next], from[next] + rims[(next + 2) & 3], to[next] - rims[next]);
            walls.add(cut(wall, sides[i], from[i] + rims[opposite], from[i] + rims[opposite]));
        }

        return new Hollow(body, walls);
    }

    private static float edge(Map<Direction, BakedQuad> cube, Direction side, boolean far)
    {
        float depth = depth(cube.get(side).getVertexData(), 0, side);

        return far ? depth : 1F - depth(cube.get(side.getOpposite()).getVertexData(), 0, side.getOpposite());
    }

    public static BakedQuad cut(BakedQuad quad, Direction direction, float from, float to)
    {
        int[] source = quad.getVertexData();
        int[] data = source.clone();
        int axis = direction.getAxis().ordinal();
        boolean positive = direction.getDirection() == Direction.AxisDirection.POSITIVE;

        for (int i = 0; i < 4; i++)
        {
            float at = depth(source, i, direction);
            float wanted = Math.max(from, Math.min(to, at));

            for (int step = 1; step < 4; step += 2)
            {
                int other = (i + step) & 3;
                float end = depth(source, other, direction);

                if (Math.abs(end - at) < 1.0E-4F)
                {
                    continue;
                }

                float part = (wanted - at) / (end - at);

                for (int uv = U; uv < U + 2; uv++)
                {
                    float a = Float.intBitsToFloat(source[i * VERTEX + uv]);
                    float b = Float.intBitsToFloat(source[other * VERTEX + uv]);

                    data[i * VERTEX + uv] = Float.floatToRawIntBits(a + (b - a) * part);
                }
            }

            data[i * VERTEX + axis] = Float.floatToRawIntBits(positive ? wanted : 1F - wanted);
        }

        return new BakedQuad(data, quad.getColorIndex(), quad.getFace(), quad.getSprite(), quad.hasShade());
    }

    private static float depth(int[] data, int vertex, Direction direction)
    {
        float value = Float.intBitsToFloat(data[vertex * VERTEX + direction.getAxis().ordinal()]);

        return direction.getDirection() == Direction.AxisDirection.POSITIVE ? value : 1F - value;
    }

    public static void emit(List<BakedQuad> quads, float shade, VertexConsumer consumer, MatrixStack stack, int light, int overlay)
    {
        for (BakedQuad quad : quads)
        {
            //? if >=1.21 {
            /*consumer.quad(stack.peek(), quad, shade, shade, shade, 1F, light, overlay);
            *///?} else {
            consumer.quad(stack.peek(), quad, shade, shade, shade, light, overlay);
            //?}
        }
    }
}
