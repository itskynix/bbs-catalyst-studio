package mchorse.bbs_mod.cinebar;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.registry.Registries;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CineWorldScanner
{
    public static final double STEP_HEIGHT = 1.0D;

    public static World world()
    {
        return MinecraftClient.getInstance().world;
    }

    public static double groundY(double x, double z, double nearY)
    {
        World world = world();
        if (world == null) return nearY;

        int bx = (int) Math.floor(x);
        int bz = (int) Math.floor(z);
        int top = (int) Math.floor(nearY) + 2;

        for (int y = top; y >= top - 6; y--)
        {
            BlockPos pos = new BlockPos(bx, y, bz);
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);

            if (!shape.isEmpty())
            {
                double surface = y + shape.getMax(Direction.Axis.Y);
                return surface;
            }
        }

        return nearY;
    }

    public static boolean canStep(double currentY, double nextGroundY)
    {
        double delta = nextGroundY - currentY;

        return delta <= STEP_HEIGHT + 0.01D && delta >= -3D;
    }

    public static boolean hasHeadroom(double x, double groundY, double z)
    {
        World world = world();
        if (world == null) return true;

        for (double h : new double[] {0.1D, 0.9D, 1.6D})
        {
            double sample = groundY + h;
            BlockPos pos = BlockPos.ofFloored(x, sample, z);
            VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);

            if (!shape.isEmpty())
            {
                double minY = pos.getY() + shape.getMin(Direction.Axis.Y);
                double maxY = pos.getY() + shape.getMax(Direction.Axis.Y);

                if (sample >= minY && sample <= maxY) return false;
            }
        }

        return true;
    }

    public static boolean canWalk(double x, double z, double currentY, double nextGroundY)
    {
        return canStep(currentY, nextGroundY) && hasHeadroom(x, nextGroundY, z);
    }

    public static String blockId(BlockState state)
    {
        return Registries.BLOCK.getId(state.getBlock()).getPath();
    }

    public static String category(BlockState state)
    {
        if (state.getBlock() instanceof BedBlock) return "bed";
        if (state.getBlock() instanceof StairsBlock) return "stairs";
        if (state.getBlock() instanceof SlabBlock) return "slab";

        String id = blockId(state);
        if (id.contains("chair") || id.contains("seat") || id.contains("bench") || id.contains("sofa")) return "seat";
        if (id.contains("door")) return "door";
        if (id.contains("chest")) return "chest";
        if (id.contains("table") || id.contains("crafting")) return "table";

        return null;
    }

    public static BlockPos findNearest(double x, double y, double z, int radius, String keyword)
    {
        World world = world();
        if (world == null) return null;

        String key = keyword.toLowerCase(Locale.ROOT).trim();
        BlockPos center = BlockPos.ofFloored(x, y, z);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;

        for (BlockPos pos : BlockPos.iterate(center.add(-radius, -3, -radius), center.add(radius, 3, radius)))
        {
            BlockState state = world.getBlockState(pos);
            if (state.isAir()) continue;

            String category = category(state);
            boolean matches = (category != null && category.equals(key)) || blockId(state).contains(key);
            if (!matches) continue;

            double distance = pos.getSquaredDistance(x, y, z);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = pos.toImmutable();
            }
        }

        return best;
    }

    public static String describeEnvironment(double x, double y, double z, float yaw)
    {
        World world = world();
        if (world == null) return "No world loaded.";

        StringBuilder out = new StringBuilder();
        double ground = groundY(x, z, y);
        out.append(String.format(Locale.ROOT, "Actor at %.1f %.1f %.1f, facing yaw %.0f, ground Y %.2f.%n", x, y, z, yaw, ground));

        double rad = Math.toRadians(yaw);
        double fx = x - Math.sin(rad);
        double fz = z + Math.cos(rad);
        double frontGround = groundY(fx, fz, ground);
        double delta = frontGround - ground;
        String front = delta > STEP_HEIGHT + 0.01D ? "wall" : delta > 0.05D ? String.format(Locale.ROOT, "step up %.2f", delta)
            : delta < -0.05D ? String.format(Locale.ROOT, "drop %.2f", -delta) : "flat";
        out.append("In front: ").append(front).append('\n');

        List<String> notable = new ArrayList<>();
        BlockPos center = BlockPos.ofFloored(x, y, z);
        for (BlockPos pos : BlockPos.iterate(center.add(-8, -2, -8), center.add(8, 3, 8)))
        {
            BlockState state = world.getBlockState(pos);
            String category = state.isAir() ? null : category(state);
            if (category == null) continue;

            double dx = pos.getX() + 0.5D - x;
            double dz = pos.getZ() + 0.5D - z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            float dirYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float relative = wrap(dirYaw - yaw);
            String side = Math.abs(relative) < 45 ? "front" : Math.abs(relative) > 135 ? "behind" : relative > 0 ? "right" : "left";

            notable.add(String.format(Locale.ROOT, "%s (%s) %.1f blocks %s at %d %d %d", category, blockId(state), distance, side, pos.getX(), pos.getY(), pos.getZ()));
            if (notable.size() >= 12) break;
        }

        out.append(notable.isEmpty() ? "Nothing notable nearby." : "Nearby: " + String.join("; ", notable));

        return out.toString();
    }

    public static float wrap(float degrees)
    {
        degrees %= 360F;
        if (degrees >= 180F) degrees -= 360F;
        if (degrees < -180F) degrees += 360F;

        return degrees;
    }
}
