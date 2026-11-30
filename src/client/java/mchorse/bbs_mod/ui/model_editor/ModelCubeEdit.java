package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

public class ModelCubeEdit
{
    private static final float FLAT = 1E-4F;

    private static final float HAIR = 1E-5F;

    public enum Source
    {
        ROW(false),

        TYPED(false),

        GIZMO(true),

        GIZMO_OWN_AXES(true);

        public final boolean gizmo;

        Source(boolean gizmo)
        {
            this.gizmo = gizmo;
        }
    }

    private record Start(ModelGroup group, ModelCube cube, boolean picked, boolean outermost, Vector3f origin, Vector3f size, Vector3f pivot, Vector3f rotate, float inflate)
    {}

    private final List<Start> starts = new ArrayList<>();
    private final Set<ModelGroup> groups = Collections.newSetFromMap(new IdentityHashMap<>());

    private final Transform from = new Transform();

    private Start leader;

    private boolean moving;
    private boolean resizing;
    private boolean turning;

    private final Vector3f pivot = new Vector3f();

    public ModelCubeEdit(Transform from)
    {
        this.from.copy(from);
    }

    public ModelCubeEdit add(ModelGroup group, ModelCube cube, boolean picked, boolean outermost, boolean leader)
    {
        Start start = new Start(group, cube, picked, outermost, new Vector3f(cube.origin), new Vector3f(cube.size), new Vector3f(cube.pivot), new Vector3f(cube.rotate), cube.inflate);

        this.starts.add(start);
        this.groups.add(group);

        if (leader)
        {
            this.leader = start;
            this.pivot.set(cube.pivot);
        }

        return this;
    }

    public int size()
    {
        return this.starts.size();
    }

    public Set<ModelGroup> groups()
    {
        return this.groups;
    }

    public boolean carry(Transform standin, boolean geometry, Source source)
    {
        Quaternionf now = quaternion(standin);
        Quaternionf was = quaternion(this.from);
        boolean quaternion = standin.rotationMode == Transform.RotationMode.QUATERNION;
        boolean absolute = source == Source.TYPED;

        this.moving |= !standin.translate.equals(this.from.translate);
        this.resizing |= !standin.scale.equals(this.from.scale);
        this.turning |= quaternion ? !now.equals(was) : !standin.rotate.equals(this.from.rotate);

        if (this.leader == null || (!this.moving && !this.resizing && !this.turning))
        {
            return false;
        }

        Vector3f move = new Vector3f(standin.translate).sub(this.from.translate);
        boolean changed = false;

        for (Start start : this.starts)
        {
            boolean leader = start == this.leader;
            boolean moves = this.moving && (geometry ? start.outermost : start.picked);
            boolean grows = this.resizing && source.gizmo;

            if (moves || grows)
            {
                Vector3f origin = new Vector3f(start.origin);
                Vector3f pivot = new Vector3f(start.pivot);

                if (moves)
                {
                    for (int i = 0; i < 3; i++)
                    {
                        float moved = move.get(i);

                        if (moved == 0F)
                        {
                            continue;
                        }

                        if (!geometry || !(leader || absolute))
                        {
                            pivot.setComponent(i, start.pivot.get(i) + moved);

                            if (geometry)
                            {
                                origin.setComponent(i, start.origin.get(i) + moved);
                            }

                            continue;
                        }

                        float corner = standin.translate.get(i);

                        pivot.setComponent(i, leader ? start.pivot.get(i) + moved : start.pivot.get(i) + (corner - start.origin.get(i)));
                        origin.setComponent(i, corner);
                    }
                }

                if (grows)
                {
                    for (int i = 0; i < 3; i++)
                    {
                        float factor = this.factor(standin, i);

                        if (factor != 1F && Math.abs(start.size.get(i)) >= FLAT)
                        {
                            origin.setComponent(i, pivot.get(i) + (origin.get(i) - pivot.get(i)) * factor);
                        }
                    }
                }

                changed |= set(start.cube.origin, origin);

                if (moves)
                {
                    changed |= set(start.cube.pivot, pivot);
                }
            }

            if (this.resizing)
            {
                changed |= set(start.cube.size, this.resized(start, standin, source));
            }

            if (this.turning)
            {
                changed |= set(start.cube.rotate, this.turned(start, standin, now, was, source));
            }
        }

        return changed;
    }

    private Vector3f resized(Start start, Transform standin, Source source)
    {
        Vector3f size = new Vector3f(start.size);

        for (int i = 0; i < 3; i++)
        {
            if (start == this.leader)
            {
                size.setComponent(i, standin.scale.get(i));

                continue;
            }

            if (source.gizmo)
            {
                float factor = this.factor(standin, i);

                if (factor != 1F)
                {
                    size.setComponent(i, start.size.get(i) * factor);
                }

                continue;
            }

            float grown = standin.scale.get(i) - this.from.scale.get(i);

            if (grown != 0F)
            {
                size.setComponent(i, source == Source.TYPED ? standin.scale.get(i) : Math.max(0F, start.size.get(i) + grown));
            }
        }

        return size;
    }

    private Vector3f turned(Start start, Transform standin, Quaternionf now, Quaternionf was, Source source)
    {
        Vector3f rotate = new Vector3f(start.rotate);
        boolean leader = start == this.leader;
        boolean euler = standin.rotationMode == Transform.RotationMode.EULER;

        if (euler && (leader || !source.gizmo))
        {
            for (int i = 0; i < 3; i++)
            {
                float turned = standin.rotate.get(i) - this.from.rotate.get(i);

                if (Math.abs(turned) >= HAIR)
                {
                    rotate.setComponent(i, leader || source == Source.TYPED ? MathUtils.toDeg(standin.rotate.get(i)) : start.rotate.get(i) + MathUtils.toDeg(turned));
                }
            }

            return rotate;
        }

        if (euler ? standin.rotate.equals(this.from.rotate, HAIR) : now.equals(was))
        {
            return rotate;
        }

        Quaternionf own = Matrices.toQuaternionZYXDegrees(start.rotate.x, start.rotate.y, start.rotate.z);
        Quaternionf rotation;

        if (leader)
        {
            rotation = new Quaternionf(now);
        }
        else if (source == Source.GIZMO_OWN_AXES)
        {
            rotation = own.mul(new Quaternionf(was).invert().mul(now));
        }
        else
        {
            rotation = new Quaternionf(now).mul(new Quaternionf(was).invert()).mul(own);
        }

        Vector3f branch = radians(start.rotate);
        Vector3f radians = Matrices.toCompatibleEulerZYXRadians(new Matrix3f().rotation(rotation.normalize()), branch, radians(start.cube.rotate), new Vector3f());

        for (int i = 0; i < 3; i++)
        {
            if (Math.abs(radians.get(i) - branch.get(i)) >= HAIR)
            {
                rotate.setComponent(i, MathUtils.toDeg(radians.get(i)));
            }
        }

        return rotate;
    }

    private static Vector3f radians(Vector3f degrees)
    {
        return new Vector3f(MathUtils.toRad(degrees.x), MathUtils.toRad(degrees.y), MathUtils.toRad(degrees.z));
    }

    public boolean pivot(int axis, float value, boolean absolute)
    {
        if (this.leader == null)
        {
            return false;
        }

        this.pivot.setComponent(axis, value);

        boolean changed = false;

        for (Start start : this.starts)
        {
            Vector3f pivot = new Vector3f(start.pivot);

            for (int i = 0; i < 3; i++)
            {
                float moved = this.pivot.get(i) - this.leader.pivot.get(i);

                if (moved != 0F)
                {
                    pivot.setComponent(i, start == this.leader || absolute ? this.pivot.get(i) : start.pivot.get(i) + moved);
                }
            }

            changed |= set(start.cube.pivot, pivot);
        }

        return changed;
    }

    public boolean inflate(float value, boolean absolute)
    {
        if (this.leader == null)
        {
            return false;
        }

        float grown = value - this.leader.inflate;
        boolean changed = false;

        for (Start start : this.starts)
        {
            float inflate = grown == 0F ? start.inflate : start == this.leader || absolute ? value : start.inflate + grown;

            if (start.cube.inflate != inflate)
            {
                start.cube.inflate = inflate;
                changed = true;
            }
        }

        return changed;
    }

    private float factor(Transform standin, int axis)
    {
        float was = this.from.scale.get(axis);

        return Math.abs(was) < FLAT ? 1F : standin.scale.get(axis) / was;
    }

    private static Quaternionf quaternion(Transform transform)
    {
        return transform.rotationMode == Transform.RotationMode.QUATERNION
            ? new Quaternionf(transform.quat)
            : Matrices.toQuaternionZYXRadians(transform.rotate.x, transform.rotate.y, transform.rotate.z);
    }

    private static boolean set(Vector3f target, Vector3f value)
    {
        if (target.equals(value))
        {
            return false;
        }

        target.set(value);

        return true;
    }
}
