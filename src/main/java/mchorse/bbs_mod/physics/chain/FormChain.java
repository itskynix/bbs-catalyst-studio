package mchorse.bbs_mod.physics.chain;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

public record FormChain(
    boolean enabled,
    Set<String> bones,
    float stiffness,
    float damping,
    float gravity,
    float mass,
    boolean selfCollision,
    float falloff,
    float bend)
{
    public static final float DEFAULT_STIFFNESS = 0.15F;
    public static final float DEFAULT_DAMPING = 0.25F;
    public static final float DEFAULT_GRAVITY = 1F;
    public static final float DEFAULT_MASS = 1F;

    public static final float DEFAULT_FALLOFF = 0.6F;

    public static final float DEFAULT_BEND = 80F;

    public static final FormChain EMPTY = new FormChain(
        false, Collections.emptySet(),
        DEFAULT_STIFFNESS, DEFAULT_DAMPING, DEFAULT_GRAVITY, DEFAULT_MASS, false,
        DEFAULT_FALLOFF, DEFAULT_BEND);

    public FormChain
    {
        bones = bones == null ? Collections.emptySet() : Collections.unmodifiableSet(new LinkedHashSet<>(bones));
    }

    public static FormChain added()
    {
        return EMPTY.withEnabled(true);
    }

    public boolean claims(String bone)
    {
        return this.enabled && this.bones.contains(bone);
    }

    public boolean isEmpty()
    {
        return !this.enabled && this.bones.isEmpty();
    }

    public FormChain withEnabled(boolean enabled)
    {
        return new FormChain(enabled, this.bones, this.stiffness, this.damping, this.gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withBone(String bone, boolean part)
    {
        Set<String> bones = new LinkedHashSet<>(this.bones);

        if (part)
        {
            bones.add(bone);
        }
        else
        {
            bones.remove(bone);
        }

        return new FormChain(this.enabled, bones, this.stiffness, this.damping, this.gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withBones(Set<String> bones)
    {
        return new FormChain(this.enabled, bones, this.stiffness, this.damping, this.gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withStiffness(float stiffness)
    {
        return new FormChain(this.enabled, this.bones, stiffness, this.damping, this.gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withDamping(float damping)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, damping, this.gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withGravity(float gravity)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, this.damping, gravity, this.mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withMass(float mass)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, this.damping, this.gravity, mass, this.selfCollision, this.falloff, this.bend);
    }

    public FormChain withFalloff(float falloff)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, this.damping, this.gravity, this.mass, this.selfCollision, falloff, this.bend);
    }

    public FormChain withBend(float bend)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, this.damping, this.gravity, this.mass, this.selfCollision, this.falloff, bend);
    }

    public FormChain withSelfCollision(boolean selfCollision)
    {
        return new FormChain(this.enabled, this.bones, this.stiffness, this.damping, this.gravity, this.mass, selfCollision, this.falloff, this.bend);
    }
}
