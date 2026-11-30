package mchorse.bbs_mod.actions;

import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class ActionRelocation
{
    private static final double EPSILON = 1E-6D;

    private final Vec3d from;
    private final Vec3d to;
    private final double yaw;

    public ActionRelocation(Vec3d from, Vec3d to, double yawDelta)
    {
        this.from = from;
        this.to = to;
        this.yaw = MathHelper.wrapDegrees(yawDelta);
    }

    public boolean isIdentity()
    {
        return this.from.squaredDistanceTo(this.to) < EPSILON * EPSILON && Math.abs(this.yaw) < EPSILON;
    }

    public Vec3d point(double x, double y, double z)
    {
        return this.to.add(this.vector(x - this.from.x, y - this.from.y, z - this.from.z));
    }

    public Vec3d vector(double x, double y, double z)
    {
        if (Math.abs(this.yaw) < EPSILON)
        {
            return new Vec3d(x, y, z);
        }

        double radians = Math.toRadians(this.yaw);
        double cos = Math.cos(radians);
        double sin = Math.sin(radians);

        return new Vec3d(x * cos - z * sin, y, x * sin + z * cos);
    }

    public BlockPos block(int x, int y, int z)
    {
        Vec3d center = this.point(x + 0.5D, y + 0.5D, z + 0.5D);

        return BlockPos.ofFloored(center.x + EPSILON, center.y + EPSILON, center.z + EPSILON);
    }

    public int quarterTurns()
    {
        return Math.floorMod((int) Math.round(this.yaw / 90D), 4);
    }

    public Vec3d hit(Vec3d hit, BlockPos oldBlock, BlockPos newBlock)
    {
        double x = hit.x - (oldBlock.getX() + 0.5D);
        double z = hit.z - (oldBlock.getZ() + 0.5D);

        for (int i = this.quarterTurns(); i > 0; i--)
        {
            double previous = x;

            x = -z;
            z = previous;
        }

        return new Vec3d(newBlock.getX() + 0.5D + x, newBlock.getY() + (hit.y - oldBlock.getY()), newBlock.getZ() + 0.5D + z);
    }

    public Direction direction(Direction direction)
    {
        if (direction.getAxis() == Direction.Axis.Y)
        {
            return direction;
        }

        for (int i = this.quarterTurns(); i > 0; i--)
        {
            direction = direction.rotateYClockwise();
        }

        return direction;
    }

    public BlockRotation rotation()
    {
        return switch (this.quarterTurns())
        {
            case 1 -> BlockRotation.CLOCKWISE_90;
            case 2 -> BlockRotation.CLOCKWISE_180;
            case 3 -> BlockRotation.COUNTERCLOCKWISE_90;
            default -> BlockRotation.NONE;
        };
    }
}
