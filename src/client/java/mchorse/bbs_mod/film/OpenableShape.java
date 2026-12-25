package mchorse.bbs_mod.film;

import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class OpenableShape
{
    public static final float BARREL_LID = 15F / 16F;
    public static final float SHULKER_LIFT = 0.5F;

    private static final Box UNIT = new Box(0D, 0D, 0D, 1D, 1D, 1D);
    private static final float KNOB = 1F / 16F;
    private static final float SHULKER_LID = 0.25F;
    private static final float SHULKER_GAP = 0.75F;
    private static final float SHULKER_GRIP = 0.45F;
    private static final double CHEST_BODY = 0.625D;
    private static final double CHEST_LID = 1.45D;
    private static final double CHEST_LID_DEPTH = 0.35D;

    private OpenableShape()
    {}

    public static Direction[] sides(Direction facing)
    {
        return facing.getAxis().isVertical()
            ? new Direction[] {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST}
            : new Direction[] {Direction.UP, facing.rotateYCounterclockwise(), Direction.DOWN, facing.rotateYClockwise()};
    }

    public static int sideAwayFrom(Direction facing, double x, double z)
    {
        if (facing.getAxis().isHorizontal())
        {
            return 3;
        }

        if (Math.abs(x) > Math.abs(z))
        {
            return x > 0D ? 1 : 3;
        }

        return z > 0D ? 2 : 0;
    }

    public static int sideOf(BlockForm form)
    {
        return form instanceof OpenableForm openable ? openable.lidSide.get() : 0;
    }

    public static Matrix4f lid(BlockState state, float openness, float degrees, int side)
    {
        float open = MathUtils.clamp(openness, 0F, 1F);
        Vector3f up = state.get(Properties.FACING).getUnitVector();

        if (OpenableModel.kindOf(state) == OpenableModel.Kind.SHULKER)
        {
            return new Matrix4f().translation(up.mul(SHULKER_LIFT * open));
        }

        Vector3f hinge = sides(state.get(Properties.FACING))[side & 3].getUnitVector();
        Vector3f axis = new Vector3f(hinge).negate().cross(up);
        Vector3f pivot = new Vector3f(0.5F, 0.5F, 0.5F).add(new Vector3f(hinge).add(up).mul(BARREL_LID * 0.5F));

        return new Matrix4f().translate(pivot).rotate(open * MathUtils.toRad(degrees), axis).translate(pivot.negate());
    }

    public static Box body(BlockState state, boolean pair)
    {
        OpenableModel.Kind kind = OpenableModel.kindOf(state);

        if (kind == OpenableModel.Kind.CHEST)
        {
            return whole(state, pair).withMaxY(CHEST_BODY);
        }

        return kind == OpenableModel.Kind.SHULKER ? along(state.get(Properties.FACING), 0F, SHULKER_GAP) : UNIT;
    }

    public static Box lidBox(BlockState state, boolean pair, float openness, float degrees, int side)
    {
        OpenableModel.Kind kind = OpenableModel.kindOf(state);

        if (kind == OpenableModel.Kind.CHEST)
        {
            Direction front = state.get(ChestBlock.FACING);
            Box box = whole(state, pair);

            return new Box(
                front.getOffsetX() < 0 ? box.maxX - CHEST_LID_DEPTH : box.minX, CHEST_BODY, front.getOffsetZ() < 0 ? box.maxZ - CHEST_LID_DEPTH : box.minZ,
                front.getOffsetX() > 0 ? box.minX + CHEST_LID_DEPTH : box.maxX, CHEST_LID, front.getOffsetZ() > 0 ? box.minZ + CHEST_LID_DEPTH : box.maxZ);
        }

        Box lid = along(state.get(Properties.FACING), kind == OpenableModel.Kind.SHULKER ? SHULKER_LID : BARREL_LID, 1F);
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();

        lid(state, openness, degrees, side).transformAab(
            new Vector3f((float) lid.minX, (float) lid.minY, (float) lid.minZ),
            new Vector3f((float) lid.maxX, (float) lid.maxY, (float) lid.maxZ), min, max);

        return new Box(min.x, min.y, min.z, max.x, max.y, max.z);
    }

    public static Vector3f handle(BlockState state, float openness, float degrees, int side, Vector3f viewer, Vector3f across)
    {
        Direction facing = state.get(Properties.FACING);
        Vector3f up = facing.getUnitVector();
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F);
        Matrix4f lid = lid(state, openness, degrees, side);

        if (OpenableModel.kindOf(state) == OpenableModel.Kind.SHULKER)
        {
            Vector3f towards = flat(across == null ? new Vector3f(viewer).sub(center) : new Vector3f(across), facing);
            float edge = Math.max(Math.abs(towards.x), Math.max(Math.abs(towards.y), Math.abs(towards.z)));

            return lid.transformPosition(center.add(towards.mul((0.5F + KNOB) / edge)).add(up.mul(SHULKER_GRIP - 0.25F)));
        }

        Vector3f hinge = sides(facing)[side & 3].getUnitVector();

        if (across != null)
        {
            Vector3f edge = new Vector3f(hinge).cross(up);

            center.add(edge.mul(0.2F * Math.signum(edge.dot(across))));
        }

        return lid.transformPosition(center.sub(hinge.mul(0.5F + KNOB)).add(up.mul((BARREL_LID + 1F) * 0.5F - 0.5F)));
    }

    public static Vector3f flat(Vector3f vector, Direction facing)
    {
        Vector3f up = facing.getUnitVector();

        vector.sub(up.mul(up.dot(vector)));

        if (vector.lengthSquared() < 1.0E-6F)
        {
            return sides(facing)[1].getUnitVector();
        }

        return vector.normalize();
    }

    private static Box whole(BlockState state, boolean pair)
    {
        BlockPos partner = pair ? OpenableModel.partnerOffset(state) : null;

        return partner == null ? UNIT : UNIT.union(UNIT.offset(partner.getX(), partner.getY(), partner.getZ()));
    }

    private static Box along(Direction facing, float from, float to)
    {
        boolean positive = facing.getDirection() == Direction.AxisDirection.POSITIVE;
        double min = positive ? from : 1F - to;
        double max = positive ? to : 1F - from;

        return switch (facing.getAxis())
        {
            case X -> new Box(min, 0D, 0D, max, 1D, 1D);
            case Y -> new Box(0D, min, 0D, 1D, max, 1D);
            case Z -> new Box(0D, 0D, min, 1D, 1D, max);
        };
    }
}
