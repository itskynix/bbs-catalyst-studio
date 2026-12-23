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
import net.minecraft.block.enums.ChestType;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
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
    private static final float CHEST_HINGE = 9F / 16F;
    private static final float CHEST_DEPTH = 7F / 16F;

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

    public static Vector3d find(IEntity holder, float transition)
    {
        HandHold hold = holder.getHold();
        IEntity door = hold == null || hold.getWeight(transition) <= 0F ? null : hold.getTarget();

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
        Vector3d from = position(holder, transition).sub(origin);
        Vector3f viewer = new Matrix4f(local).invert().transformPosition(new Vector3f((float) from.x, (float) from.y + 1F, (float) from.z));
        Vector3f handle = handle(form, renderer.shownOpenness(transition), viewer);

        if (handle == null)
        {
            return null;
        }

        local.transformPosition(handle);

        return origin.add(handle.x, handle.y, handle.z);
    }

    public static Vector3f handle(BlockForm form, float openness, Vector3f viewer)
    {
        BlockState state = form.blockState.get();
        OpenableModel.Kind kind = OpenableModel.kindOf(state);

        if (kind == null)
        {
            return null;
        }

        if (kind == OpenableModel.Kind.CHEST)
        {
            return chest(state, form.openablePair.get(), openness);
        }

        List<DoorCollision.Leaf> leaves = new ArrayList<>();

        DoorCollision.describe(form, leaves::add);

        DoorCollision.Leaf leaf = leaves.get(0);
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

    private static Vector3f chest(BlockState state, boolean pair, float openness)
    {
        Direction front = state.get(ChestBlock.FACING);
        float closed = 1F - MathUtils.clamp(openness, 0F, 1F);
        float angle = (1F - closed * closed * closed) * MathUtils.PI * 0.5F;
        float forward = 15F / 16F * (float) Math.cos(angle) - CHEST_DEPTH;
        Vector3f handle = new Vector3f(0.5F + front.getOffsetX() * forward, CHEST_HINGE + 15F / 16F * (float) Math.sin(angle), 0.5F + front.getOffsetZ() * forward);

        if (pair && state.get(ChestBlock.CHEST_TYPE) != ChestType.SINGLE)
        {
            BlockPos offset = OpenableModel.partnerOffset(state);

            handle.add(offset.getX() * 0.5F, 0F, offset.getZ() * 0.5F);
        }

        return handle;
    }
}
