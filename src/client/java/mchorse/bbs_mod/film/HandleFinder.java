package mchorse.bbs_mod.film;

import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.renderers.BlockFormRenderer;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import net.minecraft.block.BlockState;
import net.minecraft.block.ChestBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector2f;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class HandleFinder
{
    private static final float HANDLE_INSET = 3.5F / 16F;
    private static final float DOOR_HEIGHT = 1.03F;
    private static final float GATE_HEIGHT = 0.75F;
    private static final float KNOB = 1F / 16F;
    private static final float SIDE_BLEND = 0.2F;
    private static final float PUSH_WIDTH = 0.27F;
    private static final float PUSH_HEIGHT = 0.05F;
    private static final float PUSH_LOW = 0.55F;
    private static final float PUSH_LOW_FADE = 0.25F;
    private static final float PUSH_EDGE = 0.1F;
    private static final float BARREL_DEPTH = 0.7F;
    private static final float SHULKER_DEPTH = 0.56F;
    private static final float SHULKER_LIVELY = 0.5F;
    private static final float CHEST_HINGE = 9F / 16F;
    private static final float CHEST_DEPTH = 7F / 16F;
    private static final float INSIDE_HEIGHT = 0.42F;
    private static final float INSIDE_LIMIT = 0.3F;
    private static final float INSIDE_NEAR = 0.75F;
    private static final float INSIDE_SHIFT = 0.2F;
    private static final float WIDE_LIMIT = 0.75F;

    private HandleFinder()
    {}

    public static Vector3d position(IEntity entity, float transition)
    {
        return new Vector3d(
            Lerps.lerp(entity.getPrevX(), entity.getX(), transition),
            Lerps.lerp(entity.getPrevY(), entity.getY(), transition),
            Lerps.lerp(entity.getPrevZ(), entity.getZ(), transition)
        );
    }

    public static Vector3f right(IEntity entity, float transition)
    {
        float yaw = MathUtils.toRad(Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition));

        return new Vector3f(-(float) Math.cos(yaw), 0F, -(float) Math.sin(yaw));
    }

    public static boolean isContainer(BlockState state)
    {
        return OpenableModel.isContainer(state);
    }

    public static Vector3d find(IEntity holder, float transition, boolean right)
    {
        HandHold hold = holder.getHold();
        HandHold.Grasp grasp = hold == null ? null : hold.hand(right);

        if (grasp == null || grasp.getWeight(transition) <= 0F)
        {
            return null;
        }

        Vector3f across = right(holder, transition).mul(right ? 1F : -1F);
        BlockPos block = grasp.getBlock();

        if (block != null)
        {
            World world = MinecraftClient.getInstance().world;
            BlockState state = world == null ? null : world.getBlockState(block);

            if (state == null || !isContainer(state) && !PressPoint.isPressable(state))
            {
                return null;
            }

            Vector3d origin = new Vector3d(block.getX(), block.getY(), block.getZ());
            Vector3d from = position(holder, transition).sub(origin);

            if (!isContainer(state))
            {
                Vector3f press = PressPoint.find(state, block, new Vector3f((float) from.x, (float) from.y, (float) from.z), world.getTime() + transition);

                return origin.add(press.x, press.y, press.z);
            }

            Vector3f point = inside(state, true, new Vector3f((float) from.x, (float) from.y, (float) from.z), across, right, hold.getTime(transition), hold.getStir(transition));

            return origin.add(point.x, point.y, point.z);
        }

        IEntity door = grasp.getTarget();

        if (door == null || !(door.getForm() instanceof BlockForm form) || !(FormUtilsClient.getRenderer(form) instanceof BlockFormRenderer renderer))
        {
            return null;
        }

        Vector3d origin = position(door, transition);
        float bodyYaw = Lerps.lerp(door.getPrevBodyYaw(), door.getBodyYaw(), transition);
        Matrix4f local = new Matrix4f()
            .rotateY(MathUtils.toRad(-bodyYaw))
            .mul(renderer.createTransform().createMatrix())
            .translate(-0.5F, 0F, -0.5F);
        Matrix4f inverse = new Matrix4f(local).invert();
        Vector3d from = position(holder, transition).sub(origin);
        Vector3f viewer = inverse.transformPosition(new Vector3f((float) from.x, (float) from.y + 1F, (float) from.z));
        Vector3f handle;

        inverse.transformDirection(across);

        if (grasp.isPush())
        {
            handle = pushed(form, viewer, across);
        }
        else if (grasp.isInside() && isContainer(form.blockState.get()))
        {
            handle = inside(form.blockState.get(), form.openablePair.get(), viewer, across, right, hold.getTime(transition), hold.getStir(transition));
        }
        else
        {
            handle = handle(form, renderer.shownOpenness(transition), viewer, hold.right.isSameTarget(hold.left) ? across : null);
        }

        if (handle == null)
        {
            return null;
        }

        local.transformPosition(handle);

        return origin.add(handle.x, handle.y, handle.z);
    }

    public static Vector3f pushed(BlockForm form, Vector3f viewer, Vector3f across)
    {
        Box box = PushSession.shape(form.blockState.get(), form.openablePair.get());
        Vector3f center = box.getCenter().toVector3f();
        float halfX = (float) box.getLengthX() * 0.5F;
        float halfZ = (float) box.getLengthZ() * 0.5F;
        float x = viewer.x - center.x;
        float z = viewer.z - center.z;
        boolean alongX = Math.abs(x) - halfX > Math.abs(z) - halfZ;
        float half = alongX ? halfZ : halfX;
        float aside = alongX ? z : x;
        float side = Math.signum(alongX ? across.z : across.x) * Math.min(PUSH_WIDTH, half - KNOB * 2F);
        float shift = MathUtils.clamp(aside, -half + PUSH_WIDTH, half - PUSH_WIDTH);
        float up = MathUtils.clamp(viewer.y + PUSH_HEIGHT, (float) box.minY + 0.2F, (float) box.maxY - 0.08F);

        shift = half > PUSH_WIDTH ? shift + side : side;

        float low = MathUtils.clamp((PUSH_LOW - (float) box.maxY + viewer.y - 1F) / PUSH_LOW_FADE, 0F, 1F);
        float out = KNOB - (KNOB + PUSH_EDGE) * low;

        up += ((float) box.maxY + KNOB - up) * low;

        return alongX
            ? new Vector3f(center.x + Math.signum(x) * (halfX + out), up, center.z + shift)
            : new Vector3f(center.x + shift, up, center.z + Math.signum(z) * (halfZ + out));
    }

    public static Vector3f inside(BlockState state, boolean pair, Vector3f viewer, Vector3f across, boolean right, float time, Vector2f stir)
    {
        OpenableModel.Kind kind = OpenableModel.kindOf(state);
        boolean chest = kind == OpenableModel.Kind.CHEST;
        Direction facing = chest ? Direction.UP : state.get(Properties.FACING);
        boolean wide = pair && OpenableModel.isDouble(state);
        Vector3f out = facing.getUnitVector();
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F).sub(new Vector3f(out).mul(0.5F));

        if (wide)
        {
            BlockPos offset = OpenableModel.partnerOffset(state);

            center.add(offset.getX() * 0.5F, 0F, offset.getZ() * 0.5F);
        }

        Vector3f along = chest ? along(state.get(ChestBlock.FACING), across) : OpenableShape.flat(new Vector3f(across), facing);
        Vector3f away = new Vector3f(along).cross(out);
        float near = 0F;

        if (facing.getAxis().isVertical())
        {
            float distance = away.dot(new Vector3f(viewer).sub(center));

            if (distance > 0F)
            {
                away.negate();
            }

            near = MathUtils.clamp(Math.abs(distance) - INSIDE_NEAR, 0F, INSIDE_SHIFT);
        }
        else if (away.y < 0F)
        {
            away.negate();
        }

        float own = right ? 1F : -1F;
        float phase = right ? 0F : 2.3F;
        float lively = 0.6F + 0.4F * (float) Math.sin(time / 9F + phase);
        float led = right ? 1F : 0.45F;
        float limit = wide ? WIDE_LIMIT : INSIDE_LIMIT;
        float side = (wide ? 0.3F : 0.17F) + 0.06F * lively * wave(time, 23F, phase) + own * stir.x * led * (wide ? 0.34F : 0.16F);
        float deep = 0.1F * lively * wave(time, 17F, phase * 1.7F) - stir.y * led * 0.14F - near;
        float up = (chest ? INSIDE_HEIGHT : kind == OpenableModel.Kind.BARREL ? BARREL_DEPTH : SHULKER_DEPTH) + 0.09F * (kind == OpenableModel.Kind.SHULKER ? SHULKER_LIVELY : 1F) * lively * wave(time, 13F, phase);

        return center.add(along.mul(MathUtils.clamp(side, 0.05F, limit))).add(away.mul(MathUtils.clamp(deep, -INSIDE_LIMIT, INSIDE_LIMIT))).add(out.mul(up));
    }

    private static float wave(float time, float period, float phase)
    {
        return (float) Math.sin(time * MathUtils.PI * 2F / period + phase);
    }

    private static Vector3f along(Direction front, Vector3f across)
    {
        Vector3f along = new Vector3f(front.getOffsetZ(), 0F, front.getOffsetX());

        return along.dot(across) < 0F ? along.negate() : along;
    }

    public static Vector3f handle(BlockForm form, float openness, Vector3f viewer)
    {
        return handle(form, openness, viewer, null);
    }

    private static Vector3f handle(BlockForm form, float openness, Vector3f viewer, Vector3f across)
    {
        BlockState state = form.blockState.get();
        OpenableModel.Kind kind = OpenableModel.kindOf(state);

        if (kind == null)
        {
            return null;
        }

        if (kind == OpenableModel.Kind.CHEST)
        {
            return chest(state, form.openablePair.get(), openness, across);
        }

        if (kind.isContainer())
        {
            return OpenableShape.handle(state, openness, form.openAngle.get(), OpenableShape.sideOf(form), viewer, across);
        }

        List<DoorCollision.Leaf> leaves = new ArrayList<>();

        DoorCollision.describe(form, leaves::add);

        DoorCollision.Leaf leaf = leaves.get(0);

        if (across != null && leaves.size() > 1 && leaves.get(1).pivot().dot(across) > leaf.pivot().dot(across))
        {
            leaf = leaves.get(1);
        }

        float up = form instanceof DoorForm door ? door.handleUp.get() : 0F;
        float inward = form instanceof DoorForm door ? door.handleIn.get() : 0F;
        float radians = leaf.sign() * MathUtils.toRad(MathUtils.clamp(openness, -1F, 1F) * form.openAngle.get());
        Box box = leaf.box();
        float[] min = {(float) box.minX, (float) box.minY, (float) box.minZ};
        float[] max = {(float) box.maxX, (float) box.maxY, (float) box.maxZ};
        int thin = -1;

        for (int i = 0; i < 3; i++)
        {
            if ((i == 1) == (kind == OpenableModel.Kind.TRAPDOOR) && (thin < 0 || max[i] - min[i] < max[thin] - min[thin]))
            {
                thin = i;
            }
        }

        int along = 3 - thin - leaf.axis();
        Vector3f handle = new Vector3f();
        boolean far = max[along] - leaf.pivot().get(along) > leaf.pivot().get(along) - min[along];
        float inset = (kind == OpenableModel.Kind.GATE ? KNOB * 2F : HANDLE_INSET) + inward;

        handle.setComponent(along, far ? max[along] - inset : min[along] + inset);
        handle.setComponent(thin, (min[thin] + max[thin]) * 0.5F);

        if (kind == OpenableModel.Kind.TRAPDOOR)
        {
            handle.setComponent(leaf.axis(), (min[leaf.axis()] + max[leaf.axis()]) * 0.5F + up);
        }
        else
        {
            handle.y = (kind == OpenableModel.Kind.GATE ? GATE_HEIGHT : DOOR_HEIGHT) + up;
        }

        Vector3f axis = new Vector3f().setComponent(leaf.axis(), 1F);
        Quaternionf rotation = new Quaternionf().rotationAxis(radians, axis);
        Vector3f seen = new Quaternionf(rotation).conjugate().transform(new Vector3f(viewer).sub(leaf.pivot())).add(leaf.pivot());
        float side = MathUtils.clamp((seen.get(thin) - handle.get(thin)) / SIDE_BLEND, -1F, 1F);

        handle.setComponent(thin, handle.get(thin) + side * ((max[thin] - min[thin]) * 0.5F + KNOB));

        return rotation.transform(handle.sub(leaf.pivot())).add(leaf.pivot());
    }

    private static Vector3f chest(BlockState state, boolean pair, float openness, Vector3f across)
    {
        Direction front = state.get(ChestBlock.FACING);
        float closed = 1F - MathUtils.clamp(openness, 0F, 1F);
        float angle = (1F - closed * closed * closed) * MathUtils.PI * 0.5F;
        float forward = 15F / 16F * (float) Math.cos(angle) - CHEST_DEPTH;
        Vector3f handle = new Vector3f(0.5F + front.getOffsetX() * forward, CHEST_HINGE + 15F / 16F * (float) Math.sin(angle), 0.5F + front.getOffsetZ() * forward);

        boolean wide = pair && OpenableModel.isDouble(state);

        if (wide)
        {
            BlockPos offset = OpenableModel.partnerOffset(state);

            handle.add(offset.getX() * 0.5F, 0F, offset.getZ() * 0.5F);
        }

        return across == null ? handle : handle.add(along(front, across).mul(wide ? 0.4F : 0.22F));
    }
}
