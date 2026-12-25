package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.json.ModelTransformationMode;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import org.joml.Vector3f;

public final class ContainerItems
{
    private static final int COLUMNS = 9;
    private static final int ROWS = 3;
    private static final int LAYERS = 2;
    private static final float HALF = 5.5F / 16F;
    private static final float WIDE_HALF = 13F / 16F;
    private static final float FLAT = 0.32F;
    private static final float SOLID = 0.42F;
    private static final float THICKNESS = 1F / 32F;
    private static final float LAYER = 0.05F;

    public record Frame(Vector3f center, Vector3f right, Vector3f back, float half, int cells)
    {}

    private ContainerItems()
    {}

    public static Frame frame(BlockState state, boolean pair, int side)
    {
        OpenableModel.Kind kind = OpenableModel.kindOf(state);
        Vector3f center = new Vector3f(0.5F, ChestModel.FLOOR, 0.5F);
        Direction front;
        boolean wide = false;

        if (kind == OpenableModel.Kind.CHEST)
        {
            front = state.get(ChestBlock.FACING);
            wide = pair && OpenableModel.isDouble(state);

            if (wide)
            {
                BlockPos offset = OpenableModel.partnerOffset(state);

                center.add(offset.getX() * 0.5F, 0F, offset.getZ() * 0.5F);
            }
        }
        else
        {
            Direction facing = state.get(Properties.FACING);

            if (facing == Direction.DOWN || kind == OpenableModel.Kind.SHULKER && facing != Direction.UP)
            {
                return null;
            }

            front = facing == Direction.UP ? kind == OpenableModel.Kind.BARREL ? OpenableShape.sides(facing)[side & 3].getOpposite() : Direction.SOUTH : facing;
            center.y = kind == OpenableModel.Kind.SHULKER ? 0.5F : 2F / 16F;
        }

        return new Frame(center, front.rotateYCounterclockwise().getUnitVector(), front.getOpposite().getUnitVector(), wide ? WIDE_HALF : HALF, wide ? ROWS * 2 : ROWS);
    }

    public static Vector3f place(Frame frame, int slot, int size, int layer)
    {
        int rows = Math.max(1, (size + COLUMNS - 1) / COLUMNS);
        float right = (cell(frame, slot) + 0.5F) / frame.cells * 2F - 1F;
        float back = 1F - (row(slot, rows) + 0.5F) / ROWS * 2F;

        return new Vector3f(frame.center)
            .add(new Vector3f(frame.right).mul(right * frame.half + noise(slot, 1) * 0.02F))
            .add(new Vector3f(frame.back).mul(back * HALF + noise(slot, 2) * 0.02F))
            .add(0F, layer * LAYER, 0F);
    }

    private static int cell(Frame frame, int slot)
    {
        return slot % COLUMNS * frame.cells / COLUMNS;
    }

    private static int row(int slot, int rows)
    {
        return Math.min(ROWS - 1, slot / COLUMNS * ROWS / rows);
    }

    private static float noise(int slot, int salt)
    {
        int hash = slot * 73428767 ^ salt * 912931;

        hash = (hash ^ hash >>> 13) * 1274126177;

        return ((hash ^ hash >>> 16) & 1023) / 511.5F - 1F;
    }

    public static void render(OpenableForm form, float openness, MatrixStack stack, VertexConsumerProvider consumers, int light, int overlay)
    {
        PovSlotSet slots = form.contents.get();

        if (openness <= 0F || !form.showContents.get() || slots == null || slots.size() == 0)
        {
            return;
        }

        Frame frame = frame(form.blockState.get(), form.openablePair.get(), form.lidSide.get());

        if (frame == null)
        {
            return;
        }

        MinecraftClient mc = MinecraftClient.getInstance();
        int rows = Math.max(1, (slots.size() + COLUMNS - 1) / COLUMNS);
        int[] layers = new int[frame.cells * ROWS];

        for (int slot = 0; slot < slots.size(); slot++)
        {
            ItemStack item = slots.get(slot);
            int cell = row(slot, rows) * frame.cells + cell(frame, slot);

            if (item.isEmpty() || layers[cell] >= LAYERS)
            {
                continue;
            }

            Vector3f place = place(frame, slot, slots.size(), layers[cell]);
            boolean solid = mc.getItemRenderer().getModel(item, mc.world, null, 0).hasDepth();
            float scale = solid ? SOLID : FLAT;

            stack.push();
            stack.translate(place.x, place.y + (solid ? scale * 0.25F : scale * THICKNESS), place.z);
            stack.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(noise(slot, 3) * (solid ? 25F : 180F)));

            if (!solid)
            {
                stack.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90F));
            }

            stack.scale(scale, scale, scale);
            mc.getItemRenderer().renderItem(item, ModelTransformationMode.FIXED, light, overlay, stack, consumers, mc.world, 0);
            stack.pop();
            layers[cell] += 1;
        }
    }
}
