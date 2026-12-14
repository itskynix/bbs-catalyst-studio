package mchorse.bbs_mod.cinebar;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;

public final class CineCameraSafety
{
    public static final double MARGIN = 0.35D;

    public static final double MIN_DISTANCE = 0.8D;

    public static final double MAX_DISTANCE = 30D;

    private CineCameraSafety()
    {}

    public static boolean solidAt(double x, double y, double z)
    {
        World world = CineWorldScanner.world();

        if (world == null) return false;

        BlockPos pos = BlockPos.ofFloored(x, y, z);
        VoxelShape shape = world.getBlockState(pos).getCollisionShape(world, pos);

        if (shape.isEmpty()) return false;

        double lx = x - pos.getX();
        double ly = y - pos.getY();
        double lz = z - pos.getZ();

        for (Box box : shape.getBoundingBoxes())
        {
            if (lx >= box.minX - 0.05 && lx <= box.maxX + 0.05 && ly >= box.minY - 0.05 && ly <= box.maxY + 0.05 && lz >= box.minZ - 0.05 && lz <= box.maxZ + 0.05)
            {
                return true;
            }
        }

        return false;
    }

    public static double clearDistance(double lx, double ly, double lz, double dx, double dy, double dz, double wanted)
    {
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (length < 1.0E-6) return wanted;

        dx /= length;
        dy /= length;
        dz /= length;

        for (double d = 0.3D; d <= wanted + MARGIN; d += 0.1D)
        {
            if (solidAt(lx + dx * d, ly + dy * d, lz + dz * d))
            {
                return Math.max(MIN_DISTANCE, d - MARGIN);
            }
        }

        return wanted;
    }

    public static double[] orbitDirection(double yaw, double elevation)
    {
        double y = Math.toRadians(yaw);
        double e = Math.toRadians(elevation);

        return new double[] {-Math.sin(y) * Math.cos(e), Math.sin(e), Math.cos(y) * Math.cos(e)};
    }

    public static double orbitDistance(double lx, double ly, double lz, double yaw, double elevation, double wanted)
    {
        double[] d = orbitDirection(yaw, elevation);
        double distance = clearDistance(lx, ly, lz, d[0], d[1], d[2], wanted);

        double cx = lx + d[0] * distance;
        double cz = lz + d[2] * distance;
        double cy = ly + d[1] * distance;
        double ground = CineWorldScanner.groundY(cx, cz, cy);

        if (cy < ground + 0.3D && d[1] < 0)
        {
            distance = Math.max(MIN_DISTANCE, Math.min(distance, (ly - ground - 0.3D) / -d[1]));
        }

        return distance;
    }

    public static double[] safePoint(double lx, double ly, double lz, double cx, double cy, double cz)
    {
        double dx = cx - lx;
        double dy = cy - ly;
        double dz = cz - lz;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (length > MAX_DISTANCE)
        {
            double scale = MAX_DISTANCE / length;

            dx *= scale;
            dy *= scale;
            dz *= scale;
            length = MAX_DISTANCE;
        }

        if (length < MIN_DISTANCE)
        {
            return new double[] {lx + dx, ly + dy, lz + dz};
        }

        double distance = clearDistance(lx, ly, lz, dx, dy, dz, length);
        double scale = distance / length;
        double x = lx + dx * scale;
        double y = ly + dy * scale;
        double z = lz + dz * scale;
        double ground = CineWorldScanner.groundY(x, z, y);

        if (y < ground + 0.3D && ground - y < 3D)
        {
            y = ground + 0.3D;
        }

        return new double[] {x, y, z};
    }
}
