package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.forms.forms.BillboardForm;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.ExtrudedForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.forms.forms.MobForm;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import mchorse.bbs_mod.physics.collision.CollisionShape;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityDimensions;
import net.minecraft.entity.EntityType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.EmptyBlockView;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

public final class FormBounds
{
    private static final float BLOCK_SHIFT = 0.5F;

    private static final float EXTRUDED_DEPTH = 1F / 16F;

    private static final float PICTURE_DEPTH = 1F / 64F;

    private static final int QUAD_STRIDE = 8;

    private FormBounds()
    {}

    public static List<CollisionShape> of(Form form)
    {
        List<CollisionShape> shapes = null;

        try
        {
            if (form instanceof BlockForm block)
            {
                shapes = ofBlock(block.blockState.get());
            }
            else if (form instanceof ItemForm item)
            {
                shapes = ofItem(item);
            }
            else if (form instanceof BillboardForm picture)
            {
                shapes = ofPicture(picture);
            }
            else if (form instanceof ExtrudedForm extruded)
            {
                shapes = ofExtruded(extruded);
            }
            else if (form instanceof MobForm mob)
            {
                shapes = ofMob(mob);
            }
        }
        catch (Throwable e)
        {
            shapes = null;
        }

        if (shapes == null || shapes.isEmpty())
        {
            return List.of(new CollisionShape(CollisionKind.BOX, new Vector3f(0F, 0.5F, 0F), new Vector3f(), new Vector3f(1F)));
        }

        return shapes;
    }

    private static List<CollisionShape> ofBlock(BlockState state)
    {
        if (state == null)
        {
            return null;
        }

        VoxelShape outline = state.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN);

        if (outline.isEmpty())
        {
            return null;
        }

        List<CollisionShape> shapes = new ArrayList<>();

        for (Box box : outline.getBoundingBoxes())
        {
            shapes.add(box(
                (float) box.minX - BLOCK_SHIFT, (float) box.minY, (float) box.minZ - BLOCK_SHIFT,
                (float) box.maxX - BLOCK_SHIFT, (float) box.maxY, (float) box.maxZ - BLOCK_SHIFT));
        }

        return shapes;
    }

    private static List<CollisionShape> ofItem(ItemForm form)
    {
        ItemStack stack = form.stack.get();
        MinecraftClient mc = MinecraftClient.getInstance();

        if (stack == null || stack.isEmpty() || mc.getItemRenderer() == null)
        {
            return null;
        }

        BakedModel model = mc.getItemRenderer().getModel(stack, null, null, 0);

        if (model == null || model.isBuiltin())
        {
            return null;
        }

        MatrixStack matrices = new MatrixStack();

        model.getTransformation().getTransformation(form.modelTransform.get()).apply(false, matrices);
        matrices.translate(-0.5F, -0.5F, -0.5F);

        Matrix4f matrix = matrices.peek().getPositionMatrix();
        Random random = Random.create(42L);
        Vector3f min = new Vector3f(Float.MAX_VALUE);
        Vector3f max = new Vector3f(-Float.MAX_VALUE);
        Vector4f point = new Vector4f();
        boolean any = false;

        for (int side = -1; side < Direction.values().length; side++)
        {
            Direction direction = side < 0 ? null : Direction.values()[side];

            for (BakedQuad quad : model.getQuads(null, direction, random))
            {
                int[] data = quad.getVertexData();

                for (int at = 0; at + 2 < data.length; at += QUAD_STRIDE)
                {
                    point.set(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]), 1F);
                    matrix.transform(point);

                    min.min(new Vector3f(point.x, point.y, point.z));
                    max.max(new Vector3f(point.x, point.y, point.z));
                    any = true;
                }
            }
        }

        return any ? List.of(box(min.x, min.y, min.z, max.x, max.y, max.z)) : null;
    }

    private static List<CollisionShape> ofPicture(BillboardForm form)
    {
        TextureAlpha alpha = TextureAlpha.of(form.texture.get());

        if (alpha == null)
        {
            return null;
        }

        float w = alpha.width;
        float h = alpha.height;
        Vector4f crop = form.crop.get();

        int x0 = Math.max(0, Math.round(crop.x));
        int y0 = Math.max(0, Math.round(crop.y));
        int x1 = Math.min(alpha.width, Math.round(w - crop.z));
        int y1 = Math.min(alpha.height, Math.round(h - crop.w));
        int[] painted;

        if (form.offsetX.get() != 0F || form.offsetY.get() != 0F || form.rotation.get() != 0F)
        {
            painted = x1 > x0 && y1 > y0 ? new int[] {x0, y0, x1, y1} : null;
        }
        else
        {
            painted = painted(alpha, x0, y0, x1, y1);
        }

        if (painted == null)
        {
            return null;
        }

        float ratioX = w > h ? h / w : 1F;
        float ratioY = h > w ? w / h : 1F;

        float left = (painted[0] / w - 0.5F) * ratioY;
        float right = (painted[2] / w - 0.5F) * ratioY;
        float top = -(painted[1] / h - 0.5F) * ratioX;
        float bottom = -(painted[3] / h - 0.5F) * ratioX;

        return List.of(box(left, bottom, -PICTURE_DEPTH * 0.5F, right, top, PICTURE_DEPTH * 0.5F));
    }

    private static List<CollisionShape> ofExtruded(ExtrudedForm form)
    {
        TextureAlpha alpha = TextureAlpha.of(form.texture.get());

        if (alpha == null)
        {
            return null;
        }

        int[] painted = painted(alpha, 0, 0, alpha.width, alpha.height);

        if (painted == null)
        {
            return null;
        }

        float px = 0.5F;
        float py = 0.5F;

        if (alpha.width > alpha.height)
        {
            py = alpha.height / (float) alpha.width * 0.5F;
        }
        else if (alpha.height > alpha.width)
        {
            px = alpha.width / (float) alpha.height * 0.5F;
        }

        float sx = px * 2F / alpha.width;
        float sy = py * 2F / alpha.height;

        return List.of(box(
            painted[0] * sx - px, py - painted[3] * sy, -EXTRUDED_DEPTH * 0.5F,
            painted[2] * sx - px, py - painted[1] * sy, EXTRUDED_DEPTH * 0.5F));
    }

    private static List<CollisionShape> ofMob(MobForm form)
    {
        EntityType<?> type = EntityType.get(form.mobID.get()).orElse(null);

        if (type == null)
        {
            return null;
        }

        EntityDimensions dimensions = type.getDimensions();
        //? if >=1.21 {
        /*float half = dimensions.width() * 0.5F;
        *///?} else {
        float half = dimensions.width * 0.5F;
        //?}

        //? if >=1.21 {
        /*return List.of(box(-half, 0F, -half, half, dimensions.height(), half));
        *///?} else {
        return List.of(box(-half, 0F, -half, half, dimensions.height, half));
        //?}
    }

    private static int[] painted(TextureAlpha alpha, int x0, int y0, int x1, int y1)
    {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = -1;
        int maxY = -1;

        for (int y = y0; y < y1; y++)
        {
            for (int x = x0; x < x1; x++)
            {
                if (alpha.isPainted(x, y))
                {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        return maxX < 0 ? null : new int[] {minX, minY, maxX + 1, maxY + 1};
    }

    private static CollisionShape box(float x0, float y0, float z0, float x1, float y1, float z1)
    {
        return new CollisionShape(
            CollisionKind.BOX,
            new Vector3f((x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F),
            new Vector3f(),
            new Vector3f(x1 - x0, y1 - y0, z1 - z0));
    }
}
