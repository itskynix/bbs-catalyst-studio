package mchorse.bbs_mod.film;

import net.minecraft.block.BedBlock;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.enums.BedPart;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.CollisionView;

import java.util.List;

public class SeatFinder
{
    private static final double HIP_FROM_EDGE = 0.234D;
    private static final double HIP_FROM_HEAD = 1.2D;
    private static final double BED_TOP = 0.5625D;
    private static final double BED_EDGE = 0.2D;
    private static final double MAX_RISE = 1.35D;
    private static final double MAX_DROP = 1.5D;
    private static final double SAME_LEVEL = 0.2D;
    private static final double BACKREST = 0.2D;
    private static final double GUESSED_SEAT = 0.5D;

    public static Spot find(MinecraftClient mc, ClientPlayerEntity player)
    {
        if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
        {
            return ground(player);
        }

        Spot spot = locate(player.getWorld(), player.getPos(), ShapeContext.of(player), hit);

        if (spot == null)
        {
            return ground(player);
        }

        double rise = spot.sit.y - player.getY();

        return rise > MAX_RISE || rise < -MAX_DROP ? null : spot;
    }

    public static Spot locate(CollisionView world, Vec3d player, ShapeContext context, BlockHitResult hit)
    {
        BlockState state = world.getBlockState(hit.getBlockPos());

        return state.getBlock() instanceof BedBlock ? bed(world, hit, state) : furniture(world, player, context, hit, state);
    }

    private static Spot ground(ClientPlayerEntity player)
    {
        if (!player.isOnGround())
        {
            return null;
        }

        BlockPos feet = BlockPos.ofFloored(player.getPos());
        BlockState state = player.getWorld().getBlockState(feet);

        if (state.getBlock() instanceof BedBlock)
        {
            return bed(player.getWorld(), new BlockHitResult(player.getPos(), Direction.UP, feet, false), state);
        }

        return new Spot("", player.getPos(), player.getYaw(), 1F, player.getPos(), player.getYaw());
    }

    private static Spot bed(CollisionView world, BlockHitResult hit, BlockState state)
    {
        Direction toHead = state.get(BedBlock.FACING);
        BlockPos head = state.get(BedBlock.PART) == BedPart.HEAD ? hit.getBlockPos() : hit.getBlockPos().offset(toHead);
        Vec3d along = Vec3d.of(toHead.getVector());
        Vec3d across = new Vec3d(-along.z, 0D, along.x);
        Vec3d center = new Vec3d(head.getX() + 0.5D, head.getY() + BED_TOP, head.getZ() + 0.5D).subtract(along.multiply(0.5D));
        Vec3d local = hit.getPos().subtract(center);
        double length = local.dotProduct(along);
        double width = local.dotProduct(across);
        Vec3d lie = center.add(along.multiply(1D - HIP_FROM_HEAD));
        float lieYaw = yaw(along.multiply(-1D));
        String id = id(state);

        if (hit.getSide() == toHead.getOpposite() || length < -0.75D && Math.abs(width) <= BED_EDGE)
        {
            Vec3d sit = center.subtract(along.multiply(1D - HIP_FROM_EDGE));

            if (isOpen(world, center.subtract(along.multiply(1.2D))))
            {
                return new Spot(id, sit, lieYaw, 0F, lie, lieYaw);
            }
        }
        else if (Math.abs(width) > BED_EDGE)
        {
            double side = Math.signum(width);

            for (int i = 0; i < 2; i++)
            {
                Vec3d out = across.multiply(side);
                Vec3d line = center.add(along.multiply(Math.max(-0.7D, Math.min(0.7D, length))));

                if (isOpen(world, line.add(out.multiply(0.7D))))
                {
                    return new Spot(id, line.add(out.multiply(0.5D - HIP_FROM_EDGE)), yaw(out), 0F, lie, lieYaw);
                }

                side = -side;
            }
        }

        return new Spot(id, center.add(along.multiply(0.1D)), lieYaw, 1F, lie, lieYaw);
    }

    private static Spot furniture(CollisionView world, Vec3d player, ShapeContext context, BlockHitResult hit, BlockState state)
    {
        BlockPos pos = hit.getBlockPos();
        VoxelShape shape = state.getCollisionShape(world, pos, context);

        if (shape.isEmpty())
        {
            shape = state.getOutlineShape(world, pos);
        }

        if (shape.isEmpty())
        {
            return null;
        }

        List<Box> boxes = shape.getBoundingBoxes();
        Vec3d base = Vec3d.of(pos);
        Vec3d local = hit.getPos().subtract(base);
        double seat = seatHeight(boxes, hit.getSide() == Direction.UP ? local.y : Double.NaN);
        Identifier key = Registries.BLOCK.getId(state.getBlock());

        if (boxes.size() == 1 && seat > 0.75D && !state.isOpaqueFullCube(world, pos) && !key.getNamespace().equals("minecraft"))
        {
            seat = GUESSED_SEAT;
        }

        Vec3d back = backrest(boxes, seat);
        double top = pos.getY() + seat;

        if (back == null && Math.abs(top - player.y) < SAME_LEVEL)
        {
            return null;
        }

        Vec3d front = back == null ? towards(base.add(0.5D, 0D, 0.5D), player) : back.multiply(-1D);
        Vec3d across = new Vec3d(-front.z, 0D, front.x);
        double edge = frontEdge(boxes, seat, front);
        double aside = back == null ? Math.max(-0.3D, Math.min(0.3D, local.subtract(0.5D, 0D, 0.5D).dotProduct(across))) : 0D;
        Vec3d center = new Vec3d(pos.getX() + 0.5D, top, pos.getZ() + 0.5D);
        Vec3d line = center.add(across.multiply(aside));
        String id = id(state);

        if (!isOpen(world, line.add(front.multiply(edge + 0.2D))))
        {
            Vec3d sit = back == null ? new Vec3d(hit.getPos().x, top, hit.getPos().z) : line.add(front.multiply(edge - HIP_FROM_EDGE));

            return new Spot(id, sit, yaw(front), 1F, back == null ? sit : null, yaw(front));
        }

        Spot spot = new Spot(id, line.add(front.multiply(edge - HIP_FROM_EDGE)), yaw(front), 0F, null, 0F);

        for (int side = -1; side <= 1; side += 2)
        {
            Vec3d feet = across.multiply(side);

            if (spot.lie == null && world.getBlockState(BlockPos.ofFloored(center.add(feet).subtract(0D, 0.01D, 0D))).getBlock() == state.getBlock())
            {
                spot.lie = center.add(feet.multiply(HIP_FROM_HEAD - 0.5D)).add(front.multiply(Math.max(edge - 0.3D, 0D)));
                spot.lieYaw = yaw(feet);
            }
        }

        return spot;
    }

    private static double seatHeight(List<Box> boxes, double touched)
    {
        double low = Double.POSITIVE_INFINITY;
        double high = 0D;

        for (Box box : boxes)
        {
            high = Math.max(high, box.maxY);

            if (box.maxY >= 0.2D)
            {
                low = Math.min(low, box.maxY);
            }
        }

        if (low == Double.POSITIVE_INFINITY)
        {
            return high;
        }

        double seat = low;

        for (Box box : boxes)
        {
            if (box.maxY <= low + 0.2D)
            {
                seat = Math.max(seat, box.maxY);
            }
        }

        return !Double.isNaN(touched) && Math.abs(touched - seat) <= 0.25D ? touched : seat;
    }

    private static Vec3d backrest(List<Box> boxes, double seat)
    {
        double x = 0D;
        double z = 0D;
        double area = 0D;

        for (Box box : boxes)
        {
            if (box.maxY > seat + BACKREST)
            {
                double size = (box.maxX - box.minX) * (box.maxZ - box.minZ);

                x += ((box.minX + box.maxX) * 0.5D - 0.5D) * size;
                z += ((box.minZ + box.maxZ) * 0.5D - 0.5D) * size;
                area += size;
            }
        }

        if (area <= 0D || Math.max(Math.abs(x), Math.abs(z)) / area < 0.1D)
        {
            return null;
        }

        return Math.abs(x) > Math.abs(z) ? new Vec3d(Math.signum(x), 0D, 0D) : new Vec3d(0D, 0D, Math.signum(z));
    }

    private static double frontEdge(List<Box> boxes, double seat, Vec3d front)
    {
        double edge = -0.5D;

        for (Box box : boxes)
        {
            if (Math.abs(box.maxY - seat) > 0.1D)
            {
                continue;
            }

            edge = Math.max(edge, Math.max((box.minX - 0.5D) * front.x, (box.maxX - 0.5D) * front.x) + Math.max((box.minZ - 0.5D) * front.z, (box.maxZ - 0.5D) * front.z));
        }

        return edge <= -0.5D ? 0.5D : edge;
    }

    private static Vec3d towards(Vec3d from, Vec3d to)
    {
        double x = to.x - from.x;
        double z = to.z - from.z;

        return Math.abs(x) > Math.abs(z) ? new Vec3d(x < 0D ? -1D : 1D, 0D, 0D) : new Vec3d(0D, 0D, z < 0D ? -1D : 1D);
    }

    public static boolean isOpen(CollisionView world, Vec3d edge)
    {
        Box legs = new Box(edge.x - 0.1D, edge.y - 0.3D, edge.z - 0.1D, edge.x + 0.1D, edge.y + 0.1D, edge.z + 0.1D);

        return !world.getBlockCollisions(null, legs).iterator().hasNext();
    }

    private static String id(BlockState state)
    {
        return Registries.BLOCK.getId(state.getBlock()).toString();
    }

    private static float yaw(Vec3d direction)
    {
        return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
    }

    public static class Spot
    {
        public final String id;
        public final Vec3d sit;
        public final float sitYaw;
        public final float legs;
        public Vec3d lie;
        public float lieYaw;

        public Spot(String id, Vec3d sit, float sitYaw, float legs, Vec3d lie, float lieYaw)
        {
            this.id = id;
            this.sit = sit;
            this.sitYaw = sitYaw;
            this.legs = legs;
            this.lie = lie;
            this.lieYaw = lieYaw;
        }
    }
}
