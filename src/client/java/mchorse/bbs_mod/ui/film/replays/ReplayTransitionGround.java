package mchorse.bbs_mod.ui.film.replays;

import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;

final class ReplayTransitionGround
{
    private static final int SEARCH_BELOW = 4;
    private static final int SEARCH_ABOVE = 3;
    private static final double EPSILON = 1E-5D;

    static double offset(World world, Vector3d exit, Vector3d entry)
    {
        double exitFloor = floorBelow(world, exit);
        double entryFloor = floorBelow(world, entry);

        return verticalOffset(exit.y, entry.y, exitFloor, entryFloor);
    }

    static double verticalOffset(double exitY, double entryY, double exitFloor, double entryFloor)
    {
        return Double.isFinite(exitFloor) && Double.isFinite(entryFloor)
            ? exitFloor - entryFloor
            : exitY - entryY;
    }

    private static double floorBelow(World world, Vector3d point)
    {
        BlockPos pos = BlockPos.ofFloored(point.x, point.y, point.z);

        if (world == null || !point.isFinite() || !world.isChunkLoaded(pos))
        {
            return Double.NaN;
        }

        BlockPos.Mutable block = new BlockPos.Mutable();
        double floor = Double.NaN;
        int bottom = Math.max(world.getBottomY(), pos.getY() - SEARCH_BELOW);

        for (int y = pos.getY(); y >= bottom; y--)
        {
            block.set(pos.getX(), y, pos.getZ());

            for (Box box : world.getBlockState(block).getCollisionShape(world, block, ShapeContext.absent()).getBoundingBoxes())
            {
                double top = y + box.maxY;

                if (overlapsColumn(box, pos, point) && top <= point.y + EPSILON)
                {
                    floor = Double.isNaN(floor) ? top : Math.max(floor, top);
                }
            }
        }

        return floor;
    }

    static double clearFloor(World world, Vector3d point)
    {
        BlockPos pos = BlockPos.ofFloored(point.x, point.y, point.z);

        if (world == null || !point.isFinite() || !world.isChunkLoaded(pos))
        {
            return point.y;
        }

        BlockPos.Mutable block = new BlockPos.Mutable();
        int limit = pos.getY() + SEARCH_ABOVE;
        double y = point.y;

        for (int attempt = 0; attempt <= SEARCH_ABOVE; attempt++)
        {
            double lifted = y;
            int cell = MathHelper.floor(y);

            for (int by = Math.max(world.getBottomY(), cell - 1); by <= cell; by++)
            {
                block.set(pos.getX(), by, pos.getZ());

                for (Box shape : world.getBlockState(block).getCollisionShape(world, block, ShapeContext.absent()).getBoundingBoxes())
                {
                    if (overlapsColumn(shape, pos, point) && y >= by + shape.minY - EPSILON && y < by + shape.maxY)
                    {
                        lifted = Math.max(lifted, by + shape.maxY);
                    }
                }
            }

            if (lifted == y || lifted > limit)
            {
                break;
            }

            y = lifted;
        }

        return y;
    }

    private static boolean overlapsColumn(Box box, BlockPos pos, Vector3d point)
    {
        double x = point.x - pos.getX();
        double z = point.z - pos.getZ();

        return x >= box.minX && x <= box.maxX && z >= box.minZ && z <= box.maxZ;
    }
}
