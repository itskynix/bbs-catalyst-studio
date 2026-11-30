package mchorse.bbs_mod.physics.ragdoll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

public record FormRagdoll(boolean enabled, Set<String> excluded, Map<String, RagdollJoint> joints,
    float mass, float damping, float friction, float gravity, boolean selfCollide, float muscles, float muscleDamping)
{
    public static final float DEFAULT_MASS = 0F;
    public static final float DEFAULT_DAMPING = 0.3F;
    public static final float DEFAULT_FRICTION = 3F;
    public static final float DEFAULT_GRAVITY = 1F;
    public static final float DEFAULT_MUSCLES = 0F;
    public static final float DEFAULT_MUSCLE_DAMPING = 0.5F;

    public static final FormRagdoll EMPTY = new FormRagdoll(false, Collections.emptySet(), Collections.emptyMap(),
        DEFAULT_MASS, DEFAULT_DAMPING, DEFAULT_FRICTION, DEFAULT_GRAVITY, true, DEFAULT_MUSCLES, DEFAULT_MUSCLE_DAMPING);

    public FormRagdoll
    {
        excluded = excluded == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(excluded));
        joints = joints == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(joints));
    }

    public FormRagdoll(boolean enabled, Set<String> excluded, Map<String, RagdollJoint> joints)
    {
        this(enabled, excluded, joints, DEFAULT_MASS, DEFAULT_DAMPING, DEFAULT_FRICTION, DEFAULT_GRAVITY, true, DEFAULT_MUSCLES, DEFAULT_MUSCLE_DAMPING);
    }

    private FormRagdoll knobs(boolean enabled, Set<String> excluded, Map<String, RagdollJoint> joints)
    {
        return new FormRagdoll(enabled, excluded, joints, this.mass, this.damping, this.friction, this.gravity, this.selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withMass(float mass)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, mass, this.damping, this.friction, this.gravity, this.selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withDamping(float damping)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, damping, this.friction, this.gravity, this.selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withFriction(float friction)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, friction, this.gravity, this.selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withGravity(float gravity)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, this.friction, gravity, this.selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withSelfCollide(boolean selfCollide)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, this.friction, this.gravity, selfCollide, this.muscles, this.muscleDamping);
    }

    public FormRagdoll withMuscles(float muscles)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, this.friction, this.gravity, this.selfCollide, muscles, this.muscleDamping);
    }

    public FormRagdoll withMuscleDamping(float muscleDamping)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, this.friction, this.gravity, this.selfCollide, this.muscles, muscleDamping);
    }

    public FormRagdoll withMuscleTone(float muscles, float muscleDamping)
    {
        return new FormRagdoll(this.enabled, this.excluded, this.joints, this.mass, this.damping, this.friction, this.gravity, this.selfCollide, muscles, muscleDamping);
    }

    public boolean isPart(String bone)
    {
        return !this.excluded.contains(bone);
    }

    public RagdollJoint get(String bone)
    {
        return this.joints.getOrDefault(bone, RagdollJoint.DEFAULT);
    }

    public boolean isEmpty()
    {
        return this.equals(EMPTY);
    }

    public FormRagdoll withEnabled(boolean enabled)
    {
        return this.knobs(enabled, this.excluded, this.joints);
    }

    public FormRagdoll withPart(String bone, boolean part)
    {
        Set<String> excluded = new LinkedHashSet<>(this.excluded);

        if (part)
        {
            excluded.remove(bone);
        }
        else
        {
            excluded.add(bone);
        }

        return this.knobs(this.enabled, excluded, this.joints);
    }

    public FormRagdoll with(String bone, RagdollJoint joint)
    {
        Map<String, RagdollJoint> joints = new LinkedHashMap<>(this.joints);

        if (joint == null || joint.isDefault())
        {
            joints.remove(bone);
        }
        else
        {
            joints.put(bone, joint);
        }

        return this.knobs(this.enabled, this.excluded, joints);
    }
}
