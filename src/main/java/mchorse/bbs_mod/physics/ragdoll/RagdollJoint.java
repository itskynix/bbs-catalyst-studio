package mchorse.bbs_mod.physics.ragdoll;

public record RagdollJoint(RagdollJointKind kind, float swing, float swingPlane, float twistMin, float twistMax, int hingeAxis, float hingeMin, float hingeMax, String attachTo)
{
    public static final RagdollJoint DEFAULT = new RagdollJoint(RagdollJointKind.CONE, 45F, 45F, -30F, 30F, 0, 0F, 120F, "");

    public RagdollJoint
    {
        kind = kind == null ? RagdollJointKind.CONE : kind;
        swing = clamp(swing, 0F, 180F);
        swingPlane = clamp(swingPlane, 0F, 180F);
        twistMin = clamp(twistMin, -180F, 180F);
        twistMax = clamp(twistMax, twistMin, 180F);
        hingeAxis = Math.floorMod(hingeAxis, 3);
        hingeMin = clamp(hingeMin, -180F, 180F);
        hingeMax = clamp(hingeMax, hingeMin, 180F);
        attachTo = attachTo == null ? "" : attachTo;
    }

    public RagdollJoint withKind(RagdollJointKind kind)
    {
        return new RagdollJoint(kind, this.swing, this.swingPlane, this.twistMin, this.twistMax, this.hingeAxis, this.hingeMin, this.hingeMax, this.attachTo);
    }

    public RagdollJoint withSwing(float swing)
    {
        return new RagdollJoint(this.kind, swing, swing, this.twistMin, this.twistMax, this.hingeAxis, this.hingeMin, this.hingeMax, this.attachTo);
    }

    public RagdollJoint withSwingPlane(float swingPlane)
    {
        return new RagdollJoint(this.kind, this.swing, swingPlane, this.twistMin, this.twistMax, this.hingeAxis, this.hingeMin, this.hingeMax, this.attachTo);
    }

    public RagdollJoint withTwist(float min, float max)
    {
        return new RagdollJoint(this.kind, this.swing, this.swingPlane, min, max, this.hingeAxis, this.hingeMin, this.hingeMax, this.attachTo);
    }

    public RagdollJoint withHingeAxis(int axis)
    {
        return new RagdollJoint(this.kind, this.swing, this.swingPlane, this.twistMin, this.twistMax, axis, this.hingeMin, this.hingeMax, this.attachTo);
    }

    public RagdollJoint withHinge(float min, float max)
    {
        return new RagdollJoint(this.kind, this.swing, this.swingPlane, this.twistMin, this.twistMax, this.hingeAxis, min, max, this.attachTo);
    }

    public RagdollJoint withAttachTo(String attachTo)
    {
        return new RagdollJoint(this.kind, this.swing, this.swingPlane, this.twistMin, this.twistMax, this.hingeAxis, this.hingeMin, this.hingeMax, attachTo);
    }

    public boolean isDefault()
    {
        return this.equals(DEFAULT);
    }

    private static float clamp(float value, float min, float max)
    {
        return value < min ? min : Math.min(value, max);
    }
}
