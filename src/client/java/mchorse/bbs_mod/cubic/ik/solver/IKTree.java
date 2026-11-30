package mchorse.bbs_mod.cubic.ik.solver;

import mchorse.bbs_mod.utils.joml.Matrices;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class IKTree
{
    public final IKJoint[] joints;

    public final int[] parentIndex;

    public final Quaternionf[] startParentRotation;

    public final Effector[] effectors;

    public static final class Effector
    {
        public final int joint;

        public final Vector3f startPosition = new Vector3f();

        public final Vector3f position = new Vector3f();

        public final Vector3f goal = new Vector3f();

        public float weight = 1F;

        public Quaternionf orientGoal;

        public float orientWeight = 1F;

        public Effector(int joint)
        {
            this.joint = joint;
        }
    }

    private final boolean[][] moves;

    public IKTree(int jointCount, int effectorCount)
    {
        this.joints = new IKJoint[jointCount];
        this.parentIndex = new int[jointCount];
        this.startParentRotation = new Quaternionf[jointCount];
        this.effectors = new Effector[effectorCount];
        this.moves = new boolean[effectorCount][jointCount];

        for (int i = 0; i < jointCount; i++)
        {
            this.joints[i] = new IKJoint();
            this.parentIndex[i] = -1;
            this.startParentRotation[i] = new Quaternionf();
        }
    }

    public Effector effector(int e, int joint)
    {
        Effector effector = new Effector(joint);

        this.effectors[e] = effector;

        for (int j = joint; j >= 0; j = this.parentIndex[j])
        {
            this.moves[e][j] = true;
        }

        return effector;
    }

    public boolean allowTranslation(int joint, float weight)
    {
        if (this.parentIndex[joint] >= 0 || weight <= 0F)
        {
            return false;
        }

        IKJoint target = this.joints[joint];

        target.translatable = true;
        target.translationSolvable = true;
        target.translationWeight = Math.min(weight, 1F);
        target.translation.zero();

        return true;
    }

    public boolean seedRootOffset(int joint, Vector3f offset)
    {
        if (this.parentIndex[joint] >= 0)
        {
            return false;
        }

        IKJoint target = this.joints[joint];

        if (!target.translatable)
        {
            target.translatable = true;
            target.translationSolvable = false;
            target.translationWeight = 1F;
        }

        target.translation.set(offset);

        return true;
    }

    public boolean hasTranslation()
    {
        for (IKJoint joint : this.joints)
        {
            if (joint.translatable && joint.translationSolvable)
            {
                return true;
            }
        }

        return false;
    }

    public boolean moves(int e, int joint)
    {
        return this.moves[e][joint];
    }

    public float reach(int e)
    {
        Effector effector = this.effectors[e];
        float total = effector.startPosition.distance(this.joints[effector.joint].startPosition);
        int j = effector.joint;

        while (this.parentIndex[j] >= 0)
        {
            int parent = this.parentIndex[j];

            total += this.joints[j].startPosition.distance(this.joints[parent].startPosition);
            j = parent;
        }

        return total;
    }

    public int rootOf(int e)
    {
        int j = this.effectors[e].joint;

        while (this.parentIndex[j] >= 0)
        {
            j = this.parentIndex[j];
        }

        return j;
    }

    public void forward()
    {
        for (int i = 0; i < this.joints.length; i++)
        {
            IKJoint joint = this.joints[i];
            int parent = this.parentIndex[i];

            if (parent < 0)
            {
                joint.position.set(joint.startPosition);
                joint.parentRotation.set(this.startParentRotation[i]);

                if (joint.translatable)
                {
                    joint.position.add(joint.translation);
                }
            }
            else
            {
                IKJoint ancestor = this.joints[parent];
                Quaternionf delta = delta(ancestor);

                joint.parentRotation.set(delta).mul(this.startParentRotation[i]);

                Vector3f segment = new Vector3f(joint.startPosition).sub(ancestor.startPosition);

                delta.transform(segment);
                joint.position.set(ancestor.position).add(segment);
            }

            joint.worldRotation.set(joint.parentRotation).mul(Matrices.toLocalRotationZYXRadians(joint.angles));
        }

        for (Effector effector : this.effectors)
        {
            IKJoint last = this.joints[effector.joint];
            Vector3f segment = new Vector3f(effector.startPosition).sub(last.startPosition);

            delta(last).transform(segment);
            effector.position.set(last.position).add(segment);
        }
    }

    private static Quaternionf delta(IKJoint joint)
    {
        return new Quaternionf(joint.worldRotation).mul(new Quaternionf(joint.startWorldRotation).conjugate());
    }

    public Vector3f channelAxis(int jointIndex, int axis, Vector3f dest)
    {
        IKJoint joint = this.joints[jointIndex];

        if (axis == 0)
        {
            return joint.worldRotation.transform(dest.set(1F, 0F, 0F));
        }

        if (axis == 1)
        {
            return new Quaternionf(joint.parentRotation).rotateZ(joint.angles.z).transform(dest.set(0F, 1F, 0F));
        }

        return joint.parentRotation.transform(dest.set(0F, 0F, 1F));
    }

    public void rotateJointWorld(int index, Quaternionf delta)
    {
        IKJoint joint = this.joints[index];
        Quaternionf world = new Quaternionf(delta).mul(joint.worldRotation);
        Quaternionf local = new Quaternionf(joint.parentRotation).conjugate().mul(world);

        Matrices.toCompatibleEulerZYXRadians(local, joint.angles, joint.angles);
        joint.clampLimits();
        this.forward();
    }
}
