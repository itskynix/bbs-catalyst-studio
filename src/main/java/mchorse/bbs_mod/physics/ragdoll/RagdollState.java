package mchorse.bbs_mod.physics.ragdoll;

import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Quaternionf;
import mchorse.bbs_mod.physics.engine.PoseFrame;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

public class RagdollState
{
    public final PoseFrame frame = new PoseFrame();
    private final Map<String, BoneState> bones = new HashMap<>();

    private float previousAuthority = 1F;
    private float authority = 1F;

    private boolean recorded;

    public boolean isActive()
    {
        return this.recorded && (this.authority < 1F || this.previousAuthority < 1F);
    }

    public float getWeight(float transition)
    {
        float value = this.previousAuthority + (this.authority - this.previousAuthority) * transition;

        return MathUtils.clamp(1F - value, 0F, 1F);
    }

    public void setRecorded(boolean recorded)
    {
        this.recorded = recorded;
    }

    public void setAuthority(float authority, boolean teleport)
    {
        float value = MathUtils.clamp(authority, 0F, 1F);

        this.previousAuthority = teleport ? value : this.authority;
        this.authority = value;
    }

    public void set(String bone, Vector3f position, Quaternionf rotation, float authority, boolean teleport)
    {
        BoneState state = this.bones.computeIfAbsent(bone, (k) -> new BoneState());
        float value = MathUtils.clamp(authority, 0F, 1F);

        if (teleport)
        {
            state.prevPosition.set(position);
            state.prevRotation.set(rotation);
            state.prevAuthority = value;
        }
        else
        {
            state.prevPosition.set(state.position);
            state.prevRotation.set(state.rotation);
            state.prevAuthority = state.authority;
        }

        state.position.set(position);
        state.rotation.set(rotation);
        state.authority = value;
    }

    public float getWeight(String bone, float transition)
    {
        BoneState state = this.bones.get(bone);

        if (state == null)
        {
            return 0F;
        }

        float value = state.prevAuthority + (state.authority - state.prevAuthority) * transition;

        return MathUtils.clamp(1F - value, 0F, 1F);
    }

    public boolean has(String bone)
    {
        return this.bones.containsKey(bone);
    }

    public boolean get(String bone, float transition, Vector3f position, Quaternionf rotation)
    {
        BoneState state = this.bones.get(bone);

        if (state == null)
        {
            return false;
        }

        this.frame.position(state.prevPosition, state.position, transition, position);
        this.frame.rotation(state.prevRotation, state.rotation, transition, rotation);

        return true;
    }

    private static class BoneState
    {
        private final Vector3f prevPosition = new Vector3f();
        private final Quaternionf prevRotation = new Quaternionf();
        private final Vector3f position = new Vector3f();
        private final Quaternionf rotation = new Quaternionf();

        private float prevAuthority = 1F;
        private float authority = 1F;
    }
}
