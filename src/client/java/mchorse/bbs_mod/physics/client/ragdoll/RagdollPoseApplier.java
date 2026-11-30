package mchorse.bbs_mod.physics.client.ragdoll;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.client.scene.PoseEvaluation;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class RagdollPoseApplier
{
    private static boolean evaluating;

    private static boolean chainStretch;

    private RagdollPoseApplier()
    {}

    public static void setEvaluating(boolean value)
    {
        evaluating = value;
    }

    public static boolean isEvaluating()
    {
        return evaluating;
    }

    public static boolean isChainStretch()
    {
        return chainStretch;
    }

    public static void apply(Form form, ModelInstance instance, float transition)
    {
        chainStretch = false;

        if (evaluating || form == null || instance == null || !(instance.model instanceof Model cubic))
        {
            return;
        }

        if (PoseEvaluation.allows(form, PoseEvaluation.Kind.RAGDOLL))
        {
            walk(cubic, FormRagdolls.getState(form), transition);
        }

        if (PoseEvaluation.allows(form, PoseEvaluation.Kind.CHAIN))
        {
            walk(cubic, FormChains.getState(form), transition);
        }
    }

    private static void walk(Model cubic, RagdollState state, float transition)
    {
        if (state == null || !state.isActive() || state.getWeight(transition) <= 0F)
        {
            return;
        }

        chainStretch = true;
        PoseEvaluation.noteTakenIn();

        Walker walker = new Walker(state, transition);

        for (ModelGroup group : cubic.topGroups)
        {
            walker.walk(group, new Matrix4f());
        }
    }

    private static class Walker
    {
        private final RagdollState state;
        private final float transition;

        private float weight;

        private final Vector3f position = new Vector3f();
        private final Quaternionf rotation = new Quaternionf();
        private final Matrix4f inverse = new Matrix4f();
        private final Vector3f local = new Vector3f();
        private final Quaternionf parentRotation = new Quaternionf();
        private final Quaternionf simulated = new Quaternionf();

        private Walker(RagdollState state, float transition)
        {
            this.state = state;
            this.transition = transition;
        }

        private void walk(ModelGroup group, Matrix4f parent)
        {
            if (this.state.get(group.id, this.transition, this.position, this.rotation))
            {
                this.weight = this.state.getWeight(group.id, this.transition);

                if (this.weight > 0F)
                {
                    this.substitute(group, parent);
                }
            }

            Matrix4f matrix = new Matrix4f(parent);

            Vector3f pivot = group.initial.translate;
            Vector3f translate = group.current.translate;
            Vector3f scale = group.current.scale;

            if (group.offset != null)
            {
                matrix.translate(group.offset.x, group.offset.y, group.offset.z);
            }

            matrix.translate(-(translate.x - pivot.x) / 16F, (translate.y - pivot.y) / 16F, (translate.z - pivot.z) / 16F);
            matrix.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);
            matrix.rotate(group.evaluatedRotation());
            matrix.scale(scale.x, scale.y, scale.z);
            matrix.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);

            for (ModelGroup child : group.children)
            {
                this.walk(child, matrix);
            }
        }

        private void substitute(ModelGroup group, Matrix4f parent)
        {
            Vector3f pivot = group.initial.translate;
            Vector3f translate = group.current.translate;

            float dx = -(translate.x - pivot.x) / 16F + pivot.x / 16F;
            float dy = (translate.y - pivot.y) / 16F + pivot.y / 16F;
            float dz = (translate.z - pivot.z) / 16F + pivot.z / 16F;

            this.inverse.set(parent).invert();
            this.inverse.transformPosition(this.position, this.local);

            Vector3f offset = group.offset;
            float ox = offset == null ? 0F : offset.x;
            float oy = offset == null ? 0F : offset.y;
            float oz = offset == null ? 0F : offset.z;

            group.offset = new Vector3f(
                mix(ox, this.local.x - dx, this.weight),
                mix(oy, this.local.y - dy, this.weight),
                mix(oz, this.local.z - dz, this.weight));

            parent.getUnnormalizedRotation(this.parentRotation);
            this.parentRotation.conjugate().mul(this.rotation, this.simulated).normalize();

            group.orient = group.evaluatedRotation().slerp(this.simulated, this.weight);
        }

        private static float mix(float animated, float simulated, float weight)
        {
            return animated + (simulated - animated) * weight;
        }
    }
}
