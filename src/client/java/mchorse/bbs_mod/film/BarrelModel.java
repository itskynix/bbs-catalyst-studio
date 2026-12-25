package mchorse.bbs_mod.film;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class BarrelModel
{
    private static final float RIM = 2F / 16F;
    private static final float FLOOR = 2F / 16F;
    private static final Random RANDOM = Random.create();

    private static final Map<BlockState, Parts> PARTS = new HashMap<>();

    private record Parts(BakedModel closed, BakedModel open, QuadCutter.Hollow body, List<BakedQuad> lid)
    {}

    private BarrelModel()
    {}

    public static boolean render(BlockState state, float openness, float degrees, int side, MatrixStack stack, VertexConsumerProvider consumers, int light, int overlay)
    {
        BlockState closed = state.with(Properties.OPEN, false);
        BlockState open = state.with(Properties.OPEN, true);
        BakedModel closedModel = MinecraftClient.getInstance().getBlockRenderManager().getModel(closed);
        BakedModel openModel = MinecraftClient.getInstance().getBlockRenderManager().getModel(open);
        Parts parts = PARTS.get(closed);

        if (parts == null || parts.closed != closedModel || parts.open != openModel)
        {
            parts = split(closedModel, openModel, closed, open);
            PARTS.put(closed, parts);
        }

        if (parts.lid.isEmpty())
        {
            return false;
        }

        VertexConsumer consumer = consumers.getBuffer(RenderLayers.getEntityBlockLayer(closed, false));

        parts.body.emit(consumer, stack, light, overlay);

        Matrix4f lid = OpenableShape.lid(state, openness, degrees, side);
        Vector3f move = lid.getTranslation(new Vector3f());

        stack.push();
        stack.translate(move.x, move.y, move.z);
        stack.multiply(lid.getUnnormalizedRotation(new Quaternionf()));
        QuadCutter.emit(parts.lid, 1F, consumer, stack, light, overlay);
        stack.pop();

        return true;
    }

    private static Parts split(BakedModel closedModel, BakedModel openModel, BlockState closed, BlockState open)
    {
        Map<Direction, BakedQuad> shut = cube(closedModel, closed);
        Map<Direction, BakedQuad> hollow = cube(openModel, open);

        if (shut == null || hollow == null)
        {
            return new Parts(closedModel, openModel, null, List.of());
        }

        Direction facing = closed.get(Properties.FACING);

        return new Parts(closedModel, openModel, body(hollow, facing), lid(shut, facing));
    }

    public static Map<Direction, BakedQuad> cube(BakedModel model, BlockState state)
    {
        Map<Direction, BakedQuad> cube = new HashMap<>();

        if (!model.getQuads(state, null, RANDOM).isEmpty())
        {
            return null;
        }

        for (Direction side : Direction.values())
        {
            List<BakedQuad> quads = model.getQuads(state, side, RANDOM);

            if (quads.size() != 1 || quads.get(0).getFace() != side)
            {
                return null;
            }

            cube.put(side, quads.get(0));
        }

        return cube;
    }

    public static List<BakedQuad> lid(Map<Direction, BakedQuad> cube, Direction facing)
    {
        List<BakedQuad> quads = new ArrayList<>();

        for (BakedQuad quad : cube.values())
        {
            quads.add(QuadCutter.cut(quad, facing, OpenableShape.BARREL_LID, 1F));
        }

        return quads;
    }

    public static QuadCutter.Hollow body(Map<Direction, BakedQuad> cube, Direction facing)
    {
        return QuadCutter.hollow(cube, facing, null, OpenableShape.BARREL_LID, RIM, FLOOR);
    }
}
