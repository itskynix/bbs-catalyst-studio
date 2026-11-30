package mchorse.bbs_mod.physics.client.collision;

import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.CapsuleShape;
import com.github.stephengold.joltjni.CylinderShape;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RotatedTranslatedShape;
import com.github.stephengold.joltjni.ShapeResult;
import com.github.stephengold.joltjni.SphereShape;
import com.github.stephengold.joltjni.StaticCompoundShapeSettings;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.readonly.ConstShape;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

public final class JoltShapes
{
    private static final float CONVEX_RADIUS = 0.02F;

    private JoltShapes()
    {}

    public static ConstShape build(List<CollisionShapes.SubShape> shapes)
    {
        if (shapes == null || shapes.isEmpty())
        {
            return null;
        }

        if (shapes.size() == 1)
        {
            CollisionShapes.SubShape sub = shapes.get(0);
            ConstShape leaf = leaf(sub);
            ConstShape placed = new RotatedTranslatedShape(vec(sub.offset()), quat(sub.rotation()), leaf);

            JoltRelease.release(leaf);

            return placed;
        }

        StaticCompoundShapeSettings compound = new StaticCompoundShapeSettings();

        try
        {
            for (CollisionShapes.SubShape sub : shapes)
            {
                ConstShape leaf = leaf(sub);

                compound.addShape(vec(sub.offset()), quat(sub.rotation()), leaf);
                JoltRelease.release(leaf);
            }

            ShapeResult result = compound.create();

            try
            {
                if (result.hasError())
                {
                    BBSPhysics.LOGGER.warn("Could not build a compound collider: {}", result.getError());

                    return null;
                }

                return JoltRelease.take(result);
            }
            finally
            {
                JoltRelease.release(result);
            }
        }
        finally
        {
            JoltRelease.release(compound);
        }
    }

    public static ConstShape leaf(CollisionShapes.SubShape sub)
    {
        Vector3f half = sub.half();

        return switch (sub.kind())
        {
            case BOX -> new BoxShape(vec(half), rounding(Math.min(half.x, Math.min(half.y, half.z))));
            case SPHERE -> new SphereShape(half.x);
            case CAPSULE -> new CapsuleShape(half.y, half.x);
            case CYLINDER -> new CylinderShape(half.y, half.x, rounding(Math.min(half.x, half.y)));
        };
    }

    private static float rounding(float smallest)
    {
        return Math.max(Math.min(CONVEX_RADIUS, smallest * 0.5F), 1.0e-4F);
    }

    public static ConstShape speck()
    {
        return new SphereShape(0.05F);
    }

    private static Vec3 vec(Vector3f v)
    {
        return new Vec3(v.x, v.y, v.z);
    }

    private static Quat quat(Quaternionf q)
    {
        return new Quat(q.x, q.y, q.z, q.w);
    }
}
