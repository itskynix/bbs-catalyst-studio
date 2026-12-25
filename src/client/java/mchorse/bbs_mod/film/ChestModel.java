package mchorse.bbs_mod.film;

import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.TexturedRenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.ChestBlockEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;

import java.time.LocalDate;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

public final class ChestModel
{
    public static final float HEIGHT = 10F / 16F;
    public static final float FLOOR = 1F / 16F;

    private static final float RIM = 1F / 16F;
    private static final float TEXTURE = 64F;
    private static final float DEPTH = 14F;
    private static final float TALL = 10F;
    private static final float TOP = 19F;

    private static final Map<ChestType, QuadCutter.Hollow> BODIES = new EnumMap<>(ChestType.class);
    private static final Map<EntityModelLayer, ModelPart> PARTS = new HashMap<>();

    private ChestModel()
    {}

    public static boolean render(BlockEntity chest, BlockState state, float openness, MatrixStack stack, VertexConsumerProvider consumers, int light, int overlay)
    {
        BlockEntityRenderer<BlockEntity> renderer = MinecraftClient.getInstance().getBlockEntityRenderDispatcher().get(chest);

        if (renderer == null || renderer.getClass() != ChestBlockEntityRenderer.class || !Registries.BLOCK.getId(state.getBlock()).getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
        {
            return false;
        }

        ChestType type = OpenableModel.isDouble(state) ? state.get(ChestBlock.CHEST_TYPE) : ChestType.SINGLE;
        EntityModelLayer layer = switch (type)
        {
            case SINGLE -> EntityModelLayers.CHEST;
            case LEFT -> EntityModelLayers.DOUBLE_CHEST_LEFT;
            case RIGHT -> EntityModelLayers.DOUBLE_CHEST_RIGHT;
        };
        ModelPart part = PARTS.computeIfAbsent(layer, MinecraftClient.getInstance().getEntityModelLoader()::getModelPart);
        ModelPart lid = part.getChild("lid");
        ModelPart lock = part.getChild("lock");
        VertexConsumer consumer = TexturedRenderLayers.getChestTextureId(chest, type, isChristmas()).getVertexConsumer(consumers, RenderLayer::getEntityCutout);
        float closed = 1F - Math.max(0F, Math.min(1F, openness));

        lid.pitch = -(1F - closed * closed * closed) * (float) Math.PI * 0.5F;
        lock.pitch = lid.pitch;

        stack.push();
        stack.translate(0.5F, 0.5F, 0.5F);
        stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-state.get(ChestBlock.FACING).asRotation()));
        stack.translate(-0.5F, -0.5F, -0.5F);
        lid.render(stack, consumer, light, overlay);
        lock.render(stack, consumer, light, overlay);
        BODIES.computeIfAbsent(type, ChestModel::body).emit(consumer, stack, light, overlay);
        stack.pop();

        return true;
    }

    private static boolean isChristmas()
    {
        LocalDate date = LocalDate.now();

        return date.getMonthValue() == 12 && date.getDayOfMonth() >= 24 && date.getDayOfMonth() <= 26;
    }

    public static QuadCutter.Hollow body(ChestType type)
    {
        float from = type == ChestType.LEFT ? 0F : 1F;
        float width = type == ChestType.SINGLE ? 14F : 15F;
        Direction open = type == ChestType.LEFT ? Direction.WEST : type == ChestType.RIGHT ? Direction.EAST : null;

        return QuadCutter.hollow(box(from, width, open), Direction.UP, open, HEIGHT, RIM, FLOOR);
    }

    private static Map<Direction, BakedQuad> box(float from, float width, Direction open)
    {
        float x0 = from / 16F;
        float x1 = (from + width) / 16F;
        float z0 = 1F / 16F;
        float z1 = (1F + DEPTH) / 16F;
        float[] v1 = {x0, 0F, z0};
        float[] v2 = {x1, 0F, z0};
        float[] v3 = {x1, HEIGHT, z0};
        float[] v4 = {x0, HEIGHT, z0};
        float[] v5 = {x0, 0F, z1};
        float[] v6 = {x1, 0F, z1};
        float[] v7 = {x1, HEIGHT, z1};
        float[] v8 = {x0, HEIGHT, z1};
        float side = DEPTH + width;
        float low = TOP + DEPTH;
        float bottom = low + TALL;
        float west = open == Direction.WEST ? side : 0F;
        float east = open == Direction.EAST ? 0F : side;
        Map<Direction, BakedQuad> box = new EnumMap<>(Direction.class);

        box.put(Direction.DOWN, quad(Direction.DOWN, DEPTH, TOP, side, low, v6, v5, v1, v2));
        box.put(Direction.UP, quad(Direction.UP, side, low, side + width, TOP, v3, v4, v8, v7));
        box.put(Direction.WEST, quad(Direction.WEST, west, low, west + DEPTH, bottom, v1, v5, v8, v4));
        box.put(Direction.NORTH, quad(Direction.NORTH, DEPTH, low, side, bottom, v2, v1, v4, v3));
        box.put(Direction.EAST, quad(Direction.EAST, east, low, east + DEPTH, bottom, v6, v2, v3, v7));
        box.put(Direction.SOUTH, quad(Direction.SOUTH, side + DEPTH, low, side + DEPTH + width, bottom, v5, v6, v7, v8));

        return box;
    }

    private static BakedQuad quad(Direction face, float u1, float v1, float u2, float v2, float[]... corners)
    {
        int[] data = new int[QuadCutter.VERTEX * 4];

        for (int i = 0; i < 4; i++)
        {
            int at = i * QuadCutter.VERTEX;

            for (int axis = 0; axis < 3; axis++)
            {
                data[at + axis] = Float.floatToRawIntBits(corners[i][axis]);
            }

            data[at + QuadCutter.U] = Float.floatToRawIntBits((i == 0 || i == 3 ? u2 : u1) / TEXTURE);
            data[at + QuadCutter.U + 1] = Float.floatToRawIntBits((i < 2 ? v1 : v2) / TEXTURE);
        }

        return new BakedQuad(data, -1, face, null, true);
    }
}
