package mchorse.bbs_mod.climb;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.World;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;

public class ClimbProbe
{
    public static final int FOOTHOLDS = 14;

    private static final double STEP = 1.3D;
    private static final double EASY = 2.4D;
    private static final double REACH = 3.4D;
    private static final double TALL_REACH = 4.4D;
    private static final double KICK = 3.2D;
    private static final double LOW = 0.55D;
    private static final double CROUCH = 1.5D;
    private static final double CRAWL = 0.95D;
    private static final double OVER = 1.2D;
    private static final double DEEP = 1.1D;
    private static final double GRAB = 2.15D;
    private static final double NEAR = 1.3D;
    private static final double EPSILON = 1.0E-4D;
    private static final double BODY = 0.28D;
    private static final double HEIGHT = 1.8D;
    private static final double HAND = 0.3D;
    private static final double LANDING = 0.36D;
    private static final double LEG = 0.62D;
    private static final double UNEVEN = 0.55D;
    private static final double CORNER_REACH = 0.8D;
    private static final double GRIP = 0.1D;
    private static final double RISE = 3.2D;
    private static final float SLIPPERY = 0.6F;
    private static final float STUMBLE = 0.15F;
    private static final double[] RISES = {0.35D, 0.45D, 0.6D, 0.75D, 0.9D, 0.25D};
    private static final double[] SLIDES = {0D, 0.1D, 0.2D, 0.3D, 0.4D, 0.5D, 0.6D};
    private static final double[] STEPS = {0.45D, 0.35D, 0.25D};
    private static final double[] INNER = {0.42D, 0.5D, 0.36D};
    private static final double[] OUTER = {0.34D, 0.26D, 0.42D};
    private static final double[] SHIFTS = {0D, 0.1D, -0.1D, 0.2D, -0.2D, 0.3D, -0.3D};

    public static BooleanSupplier rain = () -> false;

    private final List<Box> boxes;

    public static ClimbPlan find(World world, Vec3d feet, float yaw, Boolean rightFirst, int seed)
    {
        Direction facing = Direction.fromRotation(yaw);

        return mark(world, find(collect(world, feet), feet, facing, yaw, rightFirst, seed));
    }

    private static ClimbPlan mark(World world, ClimbPlan plan)
    {
        if (plan == null)
        {
            return null;
        }

        Vector3d edge = plan.world(0D, 0D, -0.1D);
        BlockPos above = BlockPos.ofFloored(edge.x, edge.y + 0.05D, edge.z);
        BlockPos held = BlockPos.ofFloored(edge.x, edge.y - 0.05D, edge.z);
        boolean wet = world.hasRain(above) || rain.getAsBoolean() && world.isSkyVisible(above) || world.getBlockState(held).getBlock().getSlipperiness() > SLIPPERY;

        return plan.with((wet ? ClimbPlan.SLICK : 0) | (plan.random(50) < STUMBLE ? ClimbPlan.CLUMSY : 0));
    }

    private static List<Box> collect(World world, Vec3d feet)
    {
        Box region = new Box(feet.x - 2.6D, feet.y - 4D, feet.z - 2.6D, feet.x + 2.6D, feet.y + TALL_REACH + 2.2D, feet.z + 2.6D);
        List<Box> boxes = new ArrayList<>();

        for (VoxelShape shape : world.getBlockCollisions(null, region))
        {
            boxes.addAll(shape.getBoundingBoxes());
        }

        return boxes;
    }

    public static ClimbPlan shift(World world, ClimbPlan plan, boolean right, int seed)
    {
        return mark(world, shift(collect(world, new Vec3d(plan.x(), plan.y() + ClimbPlan.HANG_UP, plan.z())), plan, right, seed));
    }

    public static ClimbPlan regrip(World world, ClimbPlan plan, float progress, boolean lost, int seed)
    {
        return mark(world, regrip(collect(world, new Vec3d(plan.x(), plan.y() + ClimbPlan.HANG_UP, plan.z())), plan, progress, lost, seed));
    }

    public static ClimbPlan regrip(List<Box> boxes, ClimbPlan plan, float progress, boolean lost, int seed)
    {
        Vec3d origin = new Vec3d(plan.x(), plan.y() + ClimbPlan.HANG_UP, plan.z());
        ClimbProbe probe = local(boxes, origin, Direction.fromHorizontal(plan.facing()));
        double own = lost ? -1D : 1D;

        for (double step : SLIDES)
        {
            Found found = probe.shifted(own * step).beside(own * step, -GRIP, GRIP, -UNEVEN, UNEVEN);

            if (found != null)
            {
                ClimbPlan next = moved(found, origin, plan, lost, ClimbShift.LOST, seed);

                return next.with(plan.frame(progress).write(next));
            }
        }

        return null;
    }

    public static ClimbPlan shift(List<Box> boxes, ClimbPlan plan, boolean right, int seed)
    {
        Vec3d origin = new Vec3d(plan.x(), plan.y() + ClimbPlan.HANG_UP, plan.z());
        double own = right ? 1D : -1D;
        ClimbProbe probe = local(boxes, origin, Direction.fromHorizontal(plan.facing()));

        for (double step : STEPS)
        {
            Found found = probe.shifted(own * step).beside(own * step, -GRIP, GRIP, -UNEVEN, UNEVEN);

            if (found != null && !probe.hits(Math.min(0D, own * step) - BODY, 0.02D, -0.5D, Math.max(0D, own * step) + BODY, -ClimbPlan.HANG_UP + 0.3D, Math.min(found.face, 0D) - 0.02D))
            {
                return moved(found, origin, plan, right, ClimbShift.STRAIGHT, seed);
            }
        }

        double level = -ClimbPlan.HANG_UP;
        boolean stands = probe.isEdge(level, 0D, -own * 0.28D) && probe.isEdge(level, 0D, -own * 0.02D)
            && !probe.hits(Math.min(-own * 0.4D, own * 0.08D), level + 0.02D, 0.02D, Math.max(-own * 0.4D, own * 0.08D), level + 0.8D, 0.2D);

        for (double step : RISES)
        {
            Found found = probe.shifted(own * step).beside(own * step, -GRIP, GRIP, UNEVEN, stands ? RISE : STEP);

            if (found != null && !probe.hits(Math.min(0D, own * step) - BODY, 0.02D, -0.5D, Math.max(0D, own * step) + BODY, found.top + 0.3D, Math.min(found.face, 0D) - 0.02D))
            {
                return moved(found, origin, plan, right, ClimbShift.STRAIGHT, seed);
            }
        }

        ClimbProbe inner = local(boxes, origin, Direction.fromHorizontal(plan.facing() + (int) own & 3));

        for (double side : INNER)
        {
            Found found = inner.shifted(own * side).beside(own * side, 0.2D, CORNER_REACH, -UNEVEN, UNEVEN);

            if (found != null)
            {
                return moved(found, origin, plan, right, ClimbShift.INNER, seed);
            }
        }

        for (double side : INNER)
        {
            Found found = inner.shifted(own * side).beside(own * side, 0.2D, CORNER_REACH, UNEVEN, stands ? RISE : STEP);

            if (found != null && !probe.hits(-BODY, 0.02D, -0.5D, BODY, found.top + 0.3D, -0.02D))
            {
                return moved(found, origin, plan, right, ClimbShift.INNER, seed);
            }
        }

        ClimbProbe outer = local(boxes, origin, Direction.fromHorizontal(plan.facing() - (int) own & 3));
        double edge = probe.edge(-ClimbPlan.HANG_UP, 0D, own);

        for (double side : OUTER)
        {
            Found found = outer.shifted(own * side).beside(own * side, -edge - 0.1D, -edge + 0.1D, -UNEVEN, UNEVEN);

            if (found != null && !outer.hits(Math.min(-0.6D * own, own * side), 0.02D, found.face - 0.6D, Math.max(-0.6D * own, own * side), -ClimbPlan.HANG_UP + 0.3D, found.face - 0.02D))
            {
                return moved(found, origin, plan, right, ClimbShift.OUTER, seed);
            }
        }

        return null;
    }

    private static ClimbPlan moved(Found found, Vec3d origin, ClimbPlan plan, boolean right, int corner, int seed)
    {
        int turn = corner == ClimbShift.STRAIGHT || corner == ClimbShift.LOST ? 0 : right == (corner == ClimbShift.INNER) ? 1 : -1;
        double side = turn * ClimbPlan.HANG_OUT;
        double depth = turn == 0 ? -ClimbPlan.HANG_OUT : 0D;
        ClimbShift shift = new ClimbShift(right, corner, plan.rightHand(), plan.leftHand(), plan.grip());

        ClimbPlan next = plan(found, origin, Direction.fromHorizontal(plan.facing() + turn & 3), side, depth, -90F * turn, Math.max(plan.kind(), ClimbPlan.HANG), plan.rightFirst(), seed, shift);

        return plan.hang() ? next : next.with(plan.frame(plan.timeline().toProgress(plan.timeline().getGrab())).write(next));
    }

    private static ClimbProbe local(List<Box> boxes, Vec3d origin, Direction facing)
    {
        List<Box> local = new ArrayList<>();
        Direction right = facing.rotateYClockwise();

        for (Box box : boxes)
        {
            local.add(toLocal(box.offset(-origin.x, -origin.y, -origin.z), right, facing));
        }

        return new ClimbProbe(local);
    }

    public static ClimbPlan find(List<Box> boxes, Vec3d feet, Direction facing, float yaw, Boolean rightFirst, int seed)
    {
        Found found = local(boxes, feet, facing).search();

        return found == null ? null : plan(found, feet, facing, 0D, 0D, MathHelper.wrapDegrees(yaw - facing.getHorizontal() * 90F), found.kind, rightFirst == null ? (seed & 1) == 0 : rightFirst, seed, null);
    }

    private static ClimbPlan plan(Found found, Vec3d feet, Direction facing, double fromSide, double fromDepth, float turn, int kind, boolean rightFirst, int seed, ClimbShift shift)
    {
        Direction right = facing.rotateYClockwise();
        ClimbProbe probe = found.probe;
        double x = feet.x + right.getOffsetX() * found.side + facing.getOffsetX() * found.face;
        double z = feet.z + right.getOffsetZ() * found.side + facing.getOffsetZ() * found.face;
        float rightStop = probe.stop(found.top, found.face, 1D);
        float leftStop = probe.stop(found.top, found.face, -1D);

        return new ClimbPlan(x, feet.y + found.top, z, facing.getHorizontal(), (float) (fromSide - found.side), (float) -found.top, (float) (found.face - fromDepth),
            turn, found.airborne, kind, found.room, rightFirst,
            rightStop, leftStop, probe.hand(found.top, found.face, 1D), probe.hand(found.top, found.face, -1D),
            probe.edge(found.top, found.face, 1D), probe.edge(found.top, found.face, -1D), probe.footholds(found.top, found.face), seed, (float) found.depth, (float) found.landing, shift, 0, "");
    }

    public static boolean holds(World world, ClimbPlan plan)
    {
        return holds(world, plan, true) || holds(world, plan, false);
    }

    public static boolean holds(World world, ClimbPlan plan, boolean right)
    {
        float hand = plan.hand(right);

        if (hand == ClimbPlan.NONE)
        {
            return false;
        }

        Vec3d place = toVec(plan, right ? hand : -hand);

        return world.getBlockCollisions(null, new Box(place.x - 0.04D, place.y - 0.1D, place.z - 0.04D, place.x + 0.04D, place.y - 0.02D, place.z + 0.04D)).iterator().hasNext();
    }

    private static Vec3d toVec(ClimbPlan plan, float side)
    {
        Vector3d place = plan.world(side, 0D, -0.06D);

        return new Vec3d(place.x, place.y, place.z);
    }

    private static Box toLocal(Box box, Direction right, Direction facing)
    {
        return new Box(
            box.minX * right.getOffsetX() + box.minZ * right.getOffsetZ(), box.minY, box.minX * facing.getOffsetX() + box.minZ * facing.getOffsetZ(),
            box.maxX * right.getOffsetX() + box.maxZ * right.getOffsetZ(), box.maxY, box.maxX * facing.getOffsetX() + box.maxZ * facing.getOffsetZ()
        );
    }

    private ClimbProbe(List<Box> boxes)
    {
        this.boxes = boxes;
    }

    private Found search()
    {
        double ground = this.ground();
        List<Box> ledges = new ArrayList<>(this.boxes);

        ledges.removeIf((box) -> box.minX > 0.15D || box.maxX < -0.15D || box.minZ < 0.2D || box.minZ > NEAR || box.maxY <= 0.3D);
        ledges.sort(Comparator.comparingDouble((box) -> box.maxY));

        for (Box ledge : ledges)
        {
            double total = ledge.maxY - ground;

            if (total <= LOW || total > TALL_REACH && ledge.maxY > GRAB)
            {
                continue;
            }

            Found hanging = null;

            for (double side : SHIFTS)
            {
                Found found = this.shifted(side).check(ledge, side, total, ground < -0.1D);

                if (found != null && found.room != ClimbPlan.NO_ROOM)
                {
                    return found;
                }

                hanging = hanging == null ? found : hanging;
            }

            if (hanging != null)
            {
                return hanging;
            }
        }

        return null;
    }

    private Found beside(double side, double near, double far, double low, double high)
    {
        double level = -ClimbPlan.HANG_UP;
        List<Box> ledges = new ArrayList<>(this.boxes);

        ledges.removeIf((box) -> box.minX > 0.15D || box.maxX < -0.15D || box.minZ < near || box.minZ > far || box.maxY - level < low || box.maxY - level > high);
        ledges.sort(Comparator.comparingDouble((box) -> Math.abs(box.maxY - level)));

        for (Box ledge : ledges)
        {
            Found found = this.check(ledge, side, REACH, true);

            if (found != null && this.hand(found.top, found.face, 1D) >= GRIP && this.hand(found.top, found.face, -1D) >= GRIP)
            {
                return found;
            }
        }

        return null;
    }

    private ClimbProbe shifted(double side)
    {
        return side == 0D ? this : new ClimbProbe(this.boxes.stream().map((box) -> box.offset(-side, 0D, 0D)).toList());
    }

    private Found check(Box ledge, double side, double total, boolean airborne)
    {
        double top = ledge.maxY;
        double face = ledge.minZ;
        int kind = total <= EASY ? ClimbPlan.EASY : total <= REACH || top <= GRAB ? ClimbPlan.HANG : ClimbPlan.TALL;
        double from = Math.max(top - HEIGHT - 0.1D, 0.02D);

        if (this.hits(-BODY, from, face - 0.5D, BODY, top + 0.5D, face - 0.02D) || !this.isEdge(top, face, 0D))
        {
            return null;
        }

        if (this.hand(top, face, 1D) == ClimbPlan.NONE && this.hand(top, face, -1D) == ClimbPlan.NONE)
        {
            return null;
        }

        if (kind == ClimbPlan.TALL && !this.hits(-0.2D, top - KICK - 0.05D, face + 0.01D, 0.2D, top - KICK + 0.05D, face + 0.1D))
        {
            return null;
        }

        if (!this.hits(-0.1D, top - 0.15D, face + LANDING - 0.1D, 0.1D, top, face + LANDING + 0.1D))
        {
            return this.over(side, top, face, airborne, kind, LANDING);
        }

        if (total <= STEP)
        {
            Found over = this.hits(-0.1D, top - 0.15D, face + DEEP, 0.1D, top, face + DEEP + 0.1D) ? null : this.over(side, top, face, airborne, kind, DEEP);

            return over != null ? over : this.space(top, face) >= HEIGHT ? new Found(this, side, top, face, airborne, kind, ClimbPlan.STANDING, 0D, 0D) : null;
        }

        double space = this.space(top, face);
        int room = space >= HEIGHT ? ClimbPlan.STANDING : space >= CROUCH ? ClimbPlan.CROUCHING : space >= CRAWL ? ClimbPlan.CRAWLING : ClimbPlan.NO_ROOM;

        return room != ClimbPlan.NO_ROOM || kind != ClimbPlan.EASY ? new Found(this, side, top, face, airborne, kind, room, 0D, 0D) : null;
    }

    private Found over(double side, double top, double face, boolean airborne, int kind, double deepest)
    {
        double depth = 0.05D;

        while (depth < deepest && this.hits(-0.1D, top - 0.15D, face + depth, 0.1D, top, face + depth + 0.04D))
        {
            depth += 0.05D;
        }

        double back = face + depth;
        double landing = -ClimbPlan.DEEPEST;

        for (Box box : this.boxes)
        {
            if (box.minX < BODY && box.maxX > -BODY && box.minZ < back + 0.66D && box.maxZ > back + 0.1D && box.maxY <= top - 0.3D)
            {
                landing = Math.max(landing, box.maxY - top);
            }
        }

        double floor = landing > -ClimbPlan.DEEPEST ? landing : -ClimbPlan.FREE_FALL;
        boolean open = !this.hits(-BODY, top + 0.02D, face - 0.2D, BODY, top + OVER, back + 0.66D) && !this.hits(-BODY, top + floor + 0.02D, back + 0.1D, BODY, top + Math.max(floor + HEIGHT, 0.1D), back + 0.66D);

        return open || kind != ClimbPlan.EASY ? new Found(this, side, top, face, airborne, kind, open ? ClimbPlan.STANDING : ClimbPlan.NO_ROOM, depth, landing) : null;
    }

    private double space(double top, double face)
    {
        double space = HEIGHT;

        for (Box box : this.boxes)
        {
            if (box.minX < BODY - EPSILON && box.maxX > -BODY + EPSILON && box.minZ < face + LANDING + BODY - EPSILON && box.maxZ > face - 0.2D + EPSILON && box.maxY > top + 0.02D)
            {
                space = Math.min(space, box.minY - top);
            }
        }

        return space;
    }

    private double ground()
    {
        double ground = -10D;

        for (Box box : this.boxes)
        {
            if (box.maxY <= 0.1D && box.minX < BODY && box.maxX > -BODY && box.minZ < BODY && box.maxZ > -BODY)
            {
                ground = Math.max(ground, box.maxY);
            }
        }

        return ground;
    }

    private boolean isEdge(double top, double face, double side)
    {
        return this.hits(side - 0.03D, top - 0.1D, face + 0.02D, side + 0.03D, top, face + 0.14D);
    }

    private float edge(double top, double face, double own)
    {
        double edge = 0D;

        while (edge < 0.9D && this.isEdge(top, face, (edge + 0.05D) * own))
        {
            edge += 0.05D;
        }

        return (float) edge;
    }

    private float hand(double top, double face, double own)
    {
        for (double side = HAND; side >= 0.06D; side -= 0.04D)
        {
            double at = side * own;

            if (this.isEdge(top, face, at) && !this.hits(at - 0.07D, top + 0.03D, face - 0.12D, at + 0.07D, top + 0.25D, face + 0.12D))
            {
                return (float) side;
            }
        }

        return ClimbPlan.NONE;
    }

    private float stop(double top, double face, double own)
    {
        for (double side = 0.2D; side <= LEG; side += 0.02D)
        {
            double at = side * own;

            if (this.hits(Math.min(0.1D * own, at), top - 0.6D, face - 0.36D, Math.max(0.1D * own, at), top + 0.3D, face - 0.04D))
            {
                return (float) side;
            }
        }

        return this.hits(Math.min(0.1D * own, LEG * own), top + 0.03D, face + 0.02D, Math.max(0.1D * own, LEG * own), top + 0.5D, face + 0.3D) ? ClimbPlan.ON_TOP : ClimbPlan.NONE;
    }

    private int footholds(double top, double face)
    {
        int mask = 0;

        for (int i = 0; i < FOOTHOLDS; i++)
        {
            double up = top - ClimbPlan.FOOTHOLD * (i + 0.5D);

            if (this.hits(0.1D, up - 0.05D, face + 0.01D, 0.2D, up + 0.05D, face + 0.1D))
            {
                mask |= 1 << i;
            }

            if (this.hits(-0.2D, up - 0.05D, face + 0.01D, -0.1D, up + 0.05D, face + 0.1D))
            {
                mask |= 1 << i + FOOTHOLDS;
            }
        }

        return mask;
    }

    private boolean hits(double minX, double minY, double minZ, double maxX, double maxY, double maxZ)
    {
        for (Box box : this.boxes)
        {
            if (box.minX < maxX - EPSILON && box.maxX > minX + EPSILON && box.minY < maxY - EPSILON && box.maxY > minY + EPSILON && box.minZ < maxZ - EPSILON && box.maxZ > minZ + EPSILON)
            {
                return true;
            }
        }

        return false;
    }

    private record Found(ClimbProbe probe, double side, double top, double face, boolean airborne, int kind, int room, double depth, double landing)
    {}
}
