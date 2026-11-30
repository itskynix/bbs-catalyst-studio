package mchorse.bbs_mod.physics.client.ragdoll;

import com.github.stephengold.joltjni.FixedConstraintSettings;
import com.github.stephengold.joltjni.HingeConstraintSettings;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SwingTwistConstraintSettings;
import com.github.stephengold.joltjni.TwoBodyConstraintSettings;
import com.github.stephengold.joltjni.Vec3;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.physics.client.scene.FilmScene;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.ragdoll.RagdollJoint;
import mchorse.bbs_mod.physics.ragdoll.RagdollJointKind;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;

public final class RagdollJoints
{
    public record Built(TwoBodyConstraintSettings settings, Quaternionf frame)
    {}

    private RagdollJoints()
    {}

    public static Built build(RagdollJoint joint, String bone, String bonePath, String parentBone, String parentPath,
        String formPath, Map<String, ModelGroup> groups, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, float friction)
    {
        MatrixCacheEntry entry = matrices.get(bonePath);

        if (entry == null || entry.matrix() == null || joint.kind() == RagdollJointKind.FREE)
        {
            return null;
        }

        Matrix4f world = new Matrix4f(actorWorld).mul(entry.matrix());
        Vector3f pivot = world.getTranslation(new Vector3f());

        RVec3 point = new RVec3(
            pivot.x - scene.getOriginX(),
            pivot.y - scene.getOriginY(),
            pivot.z - scene.getOriginZ());

        return switch (joint.kind())
        {
            case FIXED -> new Built(weld(world, parentPath, matrices, actorWorld), null);
            case HINGE -> new Built(hinge(joint, world, point, friction), null);
            default -> cone(joint, bone, parentBone, pivot, point, formPath, groups, matrices, actorWorld, friction);
        };
    }

    private static TwoBodyConstraintSettings weld(Matrix4f world, String parentPath, MatrixCache matrices, Matrix4f actorWorld)
    {
        MatrixCacheEntry parentEntry = matrices.get(parentPath);

        if (parentEntry == null || parentEntry.matrix() == null)
        {
            return null;
        }

        FixedConstraintSettings fixed = new FixedConstraintSettings();

        fixed.setAutoDetectPoint(true);

        Quaternionf child = world.getUnnormalizedRotation(new Quaternionf());
        Quaternionf above = new Matrix4f(actorWorld).mul(parentEntry.matrix()).getUnnormalizedRotation(new Quaternionf());

        fixed.setAxisX1(axis(above, 1F, 0F, 0F));
        fixed.setAxisY1(axis(above, 0F, 1F, 0F));
        fixed.setAxisX2(axis(child, 1F, 0F, 0F));
        fixed.setAxisY2(axis(child, 0F, 1F, 0F));

        return fixed;
    }

    private static TwoBodyConstraintSettings hinge(RagdollJoint joint, Matrix4f world, RVec3 point, float friction)
    {
        HingeConstraintSettings hinge = new HingeConstraintSettings();
        Vector3f axis = boneAxis(world, joint.hingeAxis());
        Vector3f normal = PhysicsMath.perpendicular(axis);

        hinge.setPoint1(point);
        hinge.setPoint2(point);
        hinge.setHingeAxis1(new Vec3(axis.x, axis.y, axis.z));
        hinge.setHingeAxis2(new Vec3(axis.x, axis.y, axis.z));
        hinge.setNormalAxis1(new Vec3(normal.x, normal.y, normal.z));
        hinge.setNormalAxis2(new Vec3(normal.x, normal.y, normal.z));
        hinge.setLimitsMin((float) Math.toRadians(joint.hingeMin()));
        hinge.setLimitsMax((float) Math.toRadians(joint.hingeMax()));
        hinge.setMaxFrictionTorque(friction);

        return hinge;
    }

    private static Built cone(RagdollJoint joint, String bone, String parentBone, Vector3f pivot, RVec3 point,
        String formPath, Map<String, ModelGroup> groups, MatrixCache matrices, Matrix4f actorWorld, float friction)
    {
        SwingTwistConstraintSettings cone = new SwingTwistConstraintSettings();
        Vector3f axis = boneDirection(bone, parentBone, pivot, formPath, groups, matrices, actorWorld);
        Vector3f plane = PhysicsMath.perpendicular(axis);

        cone.setPosition1(point);
        cone.setPosition2(point);
        cone.setTwistAxis1(new Vec3(axis.x, axis.y, axis.z));
        cone.setTwistAxis2(new Vec3(axis.x, axis.y, axis.z));
        cone.setPlaneAxis1(new Vec3(plane.x, plane.y, plane.z));
        cone.setPlaneAxis2(new Vec3(plane.x, plane.y, plane.z));
        cone.setNormalHalfConeAngle((float) Math.toRadians(joint.swing()));
        cone.setPlaneHalfConeAngle((float) Math.toRadians(joint.swingPlane()));

        cone.setTwistMinAngle((float) Math.toRadians(joint.twistMin()));
        cone.setTwistMaxAngle((float) Math.toRadians(joint.twistMax()));
        cone.setMaxFrictionTorque(friction);

        Vector3f normal = new Vector3f(plane).cross(axis).normalize();
        Quaternionf frame = new Matrix3f(axis, normal, plane).getNormalizedRotation(new Quaternionf());

        return new Built(cone, frame);
    }

    private static Vector3f boneAxis(Matrix4f world, int axis)
    {
        Quaternionf rotation = world.getUnnormalizedRotation(new Quaternionf());
        Vector3f result = new Vector3f(axis == 0 ? 1F : 0F, axis == 1 ? 1F : 0F, axis == 2 ? 1F : 0F);

        return rotation.transform(result).normalize();
    }

    private static Vector3f boneDirection(String bone, String parentBone, Vector3f pivot,
        String formPath, Map<String, ModelGroup> groups, MatrixCache matrices, Matrix4f actorWorld)
    {
        Vector3f from = new Vector3f(pivot);
        ModelGroup group = groups.get(bone);

        if (group != null)
        {
            for (ModelGroup child : group.children)
            {
                Vector3f to = pivotOf(child.id, formPath, matrices, actorWorld);

                if (to != null && to.distanceSquared(from) > 1.0e-6F)
                {
                    return to.sub(from).normalize();
                }
            }
        }

        Vector3f parentPivot = pivotOf(parentBone, formPath, matrices, actorWorld);

        if (parentPivot != null && parentPivot.distanceSquared(from) > 1.0e-6F)
        {
            return from.sub(parentPivot).normalize();
        }

        return new Vector3f(0F, 1F, 0F);
    }

    private static Vector3f pivotOf(String bone, String formPath, MatrixCache matrices, Matrix4f actorWorld)
    {
        MatrixCacheEntry entry = matrices.get(StringUtils.combinePaths(formPath, bone));

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        return new Matrix4f(actorWorld).mul(entry.matrix()).getTranslation(new Vector3f());
    }

    private static Vec3 axis(Quaternionf rotation, float x, float y, float z)
    {
        Vector3f result = rotation.transform(new Vector3f(x, y, z)).normalize();

        return new Vec3(result.x, result.y, result.z);
    }
}
