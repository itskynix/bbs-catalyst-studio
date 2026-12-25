package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import net.minecraft.block.BlockState;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.EmptyBlockView;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.renderers.FormRenderer;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class DoorCollision
{
    private static final int SEGMENTS = 4;

    private DoorCollision()
    {}

    public static List<Box> touching(Box query)
    {
        return touching(query, PushSession::isPushed);
    }

    static List<Box> touching(Box query, Predicate<IEntity> ignored)
    {
        IEntity controlled = controlled();
        List<Box> found = null;

        for (IEntity entity : actors())
        {
            if (!(entity.getForm() instanceof BlockForm door) || !isSolid(door) || entity == controlled || ignored.test(entity))
            {
                continue;
            }

            double x = entity.getX();
            double y = entity.getY();
            double z = entity.getZ();
            List<Box> boxes = new ArrayList<>(SEGMENTS * 2);

            leaves(door, x, y, z, entity.getBodyYaw(), boxes::add);

            for (Box box : boxes)
            {
                if (box.intersects(query))
                {
                    if (found == null)
                    {
                        found = new ArrayList<>();
                    }

                    found.add(box);
                }
            }
        }

        return found == null ? Collections.emptyList() : found;
    }

    public static boolean isSolid(Form form)
    {
        return form instanceof BlockForm block && block.collision.get();
    }

    private static IEntity controlled()
    {
        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        return panel == null || panel.getController() == null ? null : panel.getController().getControlled();
    }

    static Iterable<IEntity> actors()
    {
        Map<IEntity, Boolean> seen = new IdentityHashMap<>();

        for (BaseFilmController controller : BBSModClient.getFilms().getControllers())
        {
            for (IEntity entity : controller.getEntities().values())
            {
                seen.put(entity, true);
            }
        }

        Recorder recorder = BBSModClient.getFilms().getRecorder();

        if (recorder != null)
        {
            for (IEntity entity : recorder.getEntities().values())
            {
                seen.put(entity, true);
            }
        }

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        boolean shown = panel != null && mchorse.bbs_mod.ui.framework.UIScreen.getCurrentMenu() == dashboard
            && dashboard.getPanels().panel == panel;

        if (shown && panel.getData() != null && panel.getController() != null)
        {
            for (IEntity entity : panel.getController().getEntities().values())
            {
                seen.put(entity, true);
            }
        }

        return seen.keySet();
    }

    public record Leaf(Box box, Vector3f pivot, int axis, float sign)
    {}

    public static void describe(BlockForm door, Consumer<Leaf> out)
    {
        BlockState state = door.blockState.get();
        OpenableModel.Kind kind = OpenableModel.kindOf(state);

        if (kind == null)
        {
            for (Box box : state.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBoxes())
            {
                out.accept(new Leaf(box, new Vector3f(0.5F, 0F, 0.5F), 1, 0F));
            }

            return;
        }

        if (kind.isContainer())
        {
            Box box = OpenableModel.outline(state);
            BlockPos partner = door.openablePair.get() ? OpenableModel.partnerOffset(state) : null;

            if (partner != null)
            {
                box = box.union(box.offset(partner.getX(), partner.getY(), partner.getZ()));
            }

            out.accept(new Leaf(box, new Vector3f(0.5F, 0F, 0.5F), 1, 0F));

            return;
        }

        BlockState closed = state.contains(Properties.OPEN) ? state.with(Properties.OPEN, false) : state;
        Box shape = closed.getCollisionShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBox();

        if (kind == OpenableModel.Kind.GATE)
        {
            boolean alongX = closed.get(FenceGateBlock.FACING).getAxis() == Direction.Axis.Z;

            for (int half = 0; half < 2; half++)
            {
                float post = half == 0 ? 1F / 16F : 15F / 16F;
                Vector3f pivot = alongX ? new Vector3f(post, 0F, 0.5F) : new Vector3f(0.5F, 0F, post);
                Box leaf = alongX
                    ? new Box(half == 0 ? shape.minX : 0.5D, shape.minY, shape.minZ, half == 0 ? 0.5D : shape.maxX, shape.maxY, shape.maxZ)
                    : new Box(shape.minX, shape.minY, half == 0 ? shape.minZ : 0.5D, shape.maxX, shape.maxY, half == 0 ? 0.5D : shape.maxZ);

                out.accept(new Leaf(leaf, pivot, 1, half == 0 ? 1F : -1F));
            }

            return;
        }

        if (kind == OpenableModel.Kind.DOOR && door.openablePair.get())
        {
            shape = shape.stretch(0D, 1D, 0D);
        }

        float[] hinge = OpenableModel.hinge(closed, kind);

        out.accept(new Leaf(shape, new Vector3f(hinge[0], hinge[1], hinge[2]), (int) hinge[3], hinge[4]));
    }

    public static float radians(BlockForm door)
    {
        return (float) Math.toRadians(Math.max(-1F, Math.min(1F, door.openness.get())) * door.openAngle.get());
    }

    public static void leaves(BlockForm door, double x, double y, double z, float bodyYaw, Consumer<Box> out)
    {
        float radians = radians(door);
        FormRenderer renderer = FormUtilsClient.getRenderer(door);
        Matrix4f local = new Matrix4f().rotateY((float) Math.toRadians(-bodyYaw));

        if (renderer != null)
        {
            local.mul(renderer.createTransform().createMatrix());
        }

        local.translate(-0.5F, 0F, -0.5F);
        describe(door, (leaf) -> turn(leaf.box(), leaf.pivot(), leaf.axis(), leaf.sign() * radians, local, x, y, z, out));
    }

    private static void turn(Box leaf, Vector3f pivot, int axis, float radians, Matrix4f local, double ox, double oy, double oz, Consumer<Box> out)
    {
        double[] min = {leaf.minX, leaf.minY, leaf.minZ};
        double[] max = {leaf.maxX, leaf.maxY, leaf.maxZ};
        int along = -1;

        for (int i = 0; i < 3; i++)
        {
            if (i != axis && (along < 0 || max[i] - min[i] > max[along] - min[along]))
            {
                along = i;
            }
        }

        Vector3f turnAxis = new Vector3f(axis == 0 ? 1F : 0F, axis == 1 ? 1F : 0F, axis == 2 ? 1F : 0F);
        Quaternionf rotation = new Quaternionf().rotateAxis(radians, turnAxis);
        Vector3f corner = new Vector3f();

        for (int s = 0; s < SEGMENTS; s++)
        {
            double[] lo = min.clone();
            double[] hi = max.clone();

            lo[along] = min[along] + (max[along] - min[along]) * s / SEGMENTS;
            hi[along] = min[along] + (max[along] - min[along]) * (s + 1) / SEGMENTS;

            double x1 = Double.MAX_VALUE;
            double y1 = Double.MAX_VALUE;
            double z1 = Double.MAX_VALUE;
            double x2 = -Double.MAX_VALUE;
            double y2 = -Double.MAX_VALUE;
            double z2 = -Double.MAX_VALUE;

            for (int c = 0; c < 8; c++)
            {
                corner.set((float) ((c & 1) == 0 ? lo[0] : hi[0]), (float) ((c & 2) == 0 ? lo[1] : hi[1]), (float) ((c & 4) == 0 ? lo[2] : hi[2]));
                corner.sub(pivot).rotate(rotation).add(pivot);
                local.transformPosition(corner);

                x1 = Math.min(x1, corner.x);
                y1 = Math.min(y1, corner.y);
                z1 = Math.min(z1, corner.z);
                x2 = Math.max(x2, corner.x);
                y2 = Math.max(y2, corner.y);
                z2 = Math.max(z2, corner.z);
            }

            out.accept(new Box(x1 + ox, y1 + oy, z1 + oz, x2 + ox, y2 + oy, z2 + oz));
        }
    }
}
