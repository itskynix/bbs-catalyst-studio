package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.model.bobj.BOBJModel;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import mchorse.bbs_mod.physics.collision.CollisionMode;
import mchorse.bbs_mod.physics.collision.CollisionShape;
import mchorse.bbs_mod.physics.collision.CollisionSlot;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class CollisionShapes
{
    public static final float PIXELS = 16F;

    private static final float MIN_HALF = 0.03F;

    private static final float MIN_CAPSULE_RADIUS = 0.04F;
    private static final float MAX_CAPSULE_RADIUS = 0.12F;

    static final float PLATE_THICKNESS = 0.015625F;

    static final float PLATE_MIN_HALF = 0.004F;

    private static final float EPS = 1.0e-6F;

    public record SubShape(CollisionKind kind, Vector3f half, Vector3f offset, Quaternionf rotation, float surface)
    {
        public SubShape(CollisionKind kind, Vector3f half, Vector3f offset, Quaternionf rotation)
        {
            this(kind, half, offset, rotation, 0F);
        }
    }

    private CollisionShapes()
    {}

    public static List<SubShape> ofBone(IModel model, String bone, CollisionSlot slot, Vector3f scale, TextureAlpha alpha)
    {
        if (slot == null || slot.mode() == CollisionMode.NONE)
        {
            return Collections.emptyList();
        }

        if (slot.mode() == CollisionMode.AUTO)
        {
            return measure(model, bone, scale);
        }

        if (slot.mode() == CollisionMode.PIXELS)
        {
            return model instanceof Model cubic ? CollisionPixels.of(cubic, bone, scale, alpha, slot.thickness(), slot.plate()) : measure(model, bone, scale);
        }

        return place(slot, model instanceof Model, scale);
    }

    public static List<SubShape> ofSelf(CollisionSlot slot, Vector3f scale)
    {
        if (slot == null || slot.mode() != CollisionMode.SHAPES)
        {
            return Collections.emptyList();
        }

        return place(slot, false, scale);
    }

    public static List<SubShape> measure(IModel model, String bone, Vector3f scale)
    {
        if (model instanceof Model cubic)
        {
            return measureCubic(cubic, bone, scale);
        }

        if (model instanceof BOBJModel bobj)
        {
            return measureBobj(bobj, bone, scale);
        }

        return Collections.emptyList();
    }

    private static List<SubShape> measureCubic(Model model, String bone, Vector3f scale)
    {
        ModelGroup group = model.getGroup(bone);

        if (group == null || group.cubes.isEmpty())
        {
            return Collections.emptyList();
        }

        List<SubShape> shapes = new ArrayList<>(group.cubes.size());
        Vector3f pivot = group.initial.translate;

        for (ModelCube cube : group.cubes)
        {
            shapes.add(ofCube(cube, pivot, scale));
        }

        return shapes;
    }

    static SubShape ofCube(ModelCube cube, Vector3f bonePivot, Vector3f scale)
    {
        float grow = cube.inflate;

        float ax = (cube.origin.x - grow) / PIXELS;
        float ay = (cube.origin.y - grow) / PIXELS;
        float az = (cube.origin.z - grow) / PIXELS;
        float bx = (cube.origin.x + cube.size.x + grow) / PIXELS;
        float by = (cube.origin.y + cube.size.y + grow) / PIXELS;
        float bz = (cube.origin.z + cube.size.z + grow) / PIXELS;

        Vector3f half = new Vector3f(
            Math.max(Math.abs(bx - ax) * 0.5F * scale.x, MIN_HALF),
            Math.max(Math.abs(by - ay) * 0.5F * scale.y, MIN_HALF),
            Math.max(Math.abs(bz - az) * 0.5F * scale.z, MIN_HALF));

        Vector3f center = new Vector3f((ax + bx) * 0.5F, (ay + by) * 0.5F, (az + bz) * 0.5F);
        Quaternionf rotation = new Quaternionf();

        intoBoneFrame(center, rotation, cube, bonePivot, scale);

        return new SubShape(CollisionKind.BOX, half, center, rotation);
    }

    static void intoBoneFrame(Vector3f point, Quaternionf rotation, ModelCube cube, Vector3f bonePivot, Vector3f scale)
    {
        if (cube.rotate.x != 0F || cube.rotate.y != 0F || cube.rotate.z != 0F)
        {
            rotation
                .rotateZ(MathUtils.toRad(cube.rotate.z))
                .rotateY(MathUtils.toRad(cube.rotate.y))
                .rotateX(MathUtils.toRad(cube.rotate.x));

            Vector3f cubePivot = new Vector3f(cube.pivot).div(PIXELS);

            point.sub(cubePivot);
            rotation.transform(point);
            point.add(cubePivot);
        }

        point.sub(bonePivot.x / PIXELS, bonePivot.y / PIXELS, bonePivot.z / PIXELS);
        point.mul(scale);

        flipY180(point, rotation);
    }

    private static List<SubShape> measureBobj(BOBJModel model, String bone, Vector3f scale)
    {
        BOBJBone bobjBone = model.getArmature().bones.get(bone);

        if (bobjBone == null)
        {
            return Collections.emptyList();
        }

        Vector3f direction = null;

        for (BOBJBone candidate : model.getArmature().orderedBones)
        {
            if (candidate != null && candidate.parentBone == bobjBone)
            {
                Vector3f offset = candidate.relBoneMat.getTranslation(new Vector3f());

                if (offset.lengthSquared() > EPS * EPS)
                {
                    direction = offset;

                    break;
                }
            }
        }

        List<SubShape> shapes = new ArrayList<>(1);

        float uniform = Math.max(scale.x, Math.max(scale.y, scale.z));

        if (direction == null)
        {
            float radius = 0.08F * uniform;

            shapes.add(new SubShape(CollisionKind.SPHERE, new Vector3f(radius, radius, radius), new Vector3f(), new Quaternionf()));

            return shapes;
        }

        float raw = direction.length();
        float length = raw * uniform;
        float radius = Math.min(Math.max(length * 0.25F, MIN_CAPSULE_RADIUS), MAX_CAPSULE_RADIUS);
        float halfHeight = Math.max(length * 0.5F - radius, 0.005F);

        Vector3f offset = new Vector3f(direction).mul(scale).mul(0.5F);
        Quaternionf rotation = new Quaternionf().rotationTo(0F, 1F, 0F, direction.x / raw, direction.y / raw, direction.z / raw);

        shapes.add(new SubShape(CollisionKind.CAPSULE, new Vector3f(radius, halfHeight, radius), offset, rotation));

        return shapes;
    }

    private static List<SubShape> place(CollisionSlot slot, boolean flip, Vector3f scale)
    {
        List<SubShape> shapes = new ArrayList<>(slot.shapes().size());

        for (CollisionShape shape : slot.shapes())
        {
            shapes.add(place(shape, flip, scale));
        }

        return shapes;
    }

    public static SubShape place(CollisionShape shape, boolean flip, Vector3f scale)
    {
        Vector3f size = shape.size();

        float lateral = Math.max(scale.x, scale.z);

        Vector3f half = switch (shape.kind())
        {
            case BOX -> new Vector3f(
                Math.max(size.x * 0.5F * scale.x, MIN_HALF),
                Math.max(size.y * 0.5F * scale.y, MIN_HALF),
                Math.max(size.z * 0.5F * scale.z, MIN_HALF));
            case SPHERE ->
            {
                float radius = Math.max(size.x * 0.5F * Math.max(lateral, scale.y), MIN_HALF);

                yield new Vector3f(radius, radius, radius);
            }
            case CAPSULE ->
            {
                float radius = Math.max(size.x * 0.5F * lateral, MIN_HALF);

                yield new Vector3f(radius, Math.max(size.y * 0.5F * scale.y - radius, MIN_HALF), radius);
            }
            case CYLINDER ->
            {
                float radius = Math.max(size.x * 0.5F * lateral, MIN_HALF);

                yield new Vector3f(radius, Math.max(size.y * 0.5F * scale.y, MIN_HALF), radius);
            }
        };

        Vector3f offset = new Vector3f(shape.offset()).mul(scale);
        Vector3f euler = shape.rotation();
        Quaternionf rotation = new Quaternionf()
            .rotateZ(MathUtils.toRad(euler.z))
            .rotateY(MathUtils.toRad(euler.y))
            .rotateX(MathUtils.toRad(euler.x));

        if (flip)
        {
            flipY180(offset, rotation);
        }

        return new SubShape(shape.kind(), half, offset, rotation);
    }

    public static SubShape carry(SubShape shape, Matrix4f relative)
    {
        Vector3f translation = relative.getTranslation(new Vector3f());
        Quaternionf rotation = relative.getUnnormalizedRotation(new Quaternionf()).normalize();
        Vector3f scale = relative.getScale(new Vector3f());

        Vector3f offset = new Vector3f(shape.offset()).mul(scale);

        rotation.transform(offset).add(translation);

        Vector3f half = new Vector3f(shape.half());

        if (shape.kind() == CollisionKind.BOX)
        {
            half.mul(scale);
        }
        else
        {
            float lateral = Math.max(scale.x, scale.z);

            half.set(half.x * lateral, half.y * scale.y, half.z * lateral);
        }

        return new SubShape(shape.kind(), half, offset, rotation.mul(shape.rotation(), new Quaternionf()), shape.surface());
    }

    public static void flipY180(Vector3f offset, Quaternionf rotation)
    {
        offset.set(-offset.x, offset.y, -offset.z);

        Quaternionf flip = new Quaternionf().rotateY(MathUtils.PI);

        flip.mul(rotation, rotation);
        rotation.mul(flip);
    }

    public static float boneSize(IModel model, String bone, Vector3f scale)
    {
        float biggest = 0F;

        for (SubShape shape : measure(model, bone, scale))
        {
            Vector3f half = shape.half();

            biggest = Math.max(biggest, 2F * Math.max(half.x, Math.max(half.y, half.z)));
        }

        return biggest;
    }
}
