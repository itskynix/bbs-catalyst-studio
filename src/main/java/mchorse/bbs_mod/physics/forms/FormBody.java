package mchorse.bbs_mod.physics.forms;

public record FormBody(boolean enabled, boolean passive, float mass, float friction, float restitution,
    float linearDamping, float angularDamping, float gravity, boolean asleep, int lockMove, int lockSpin)
{
    public static final float DEFAULT_MASS = 10F;
    public static final float DEFAULT_FRICTION = 0.5F;
    public static final float DEFAULT_RESTITUTION = 0.2F;
    public static final float DEFAULT_LINEAR_DAMPING = 0.02F;
    public static final float DEFAULT_ANGULAR_DAMPING = 0.02F;
    public static final float DEFAULT_GRAVITY = 1F;

    public static final int AXIS_X = 1;
    public static final int AXIS_Y = 2;
    public static final int AXIS_Z = 4;

    public static final FormBody EMPTY = new FormBody(false, false, DEFAULT_MASS, DEFAULT_FRICTION, DEFAULT_RESTITUTION,
        DEFAULT_LINEAR_DAMPING, DEFAULT_ANGULAR_DAMPING, DEFAULT_GRAVITY, false, 0, 0);

    public FormBody
    {
        lockMove &= AXIS_X | AXIS_Y | AXIS_Z;
        lockSpin &= AXIS_X | AXIS_Y | AXIS_Z;
    }

    public static FormBody added()
    {
        return EMPTY.with(true);
    }

    public FormBody with(boolean enabled)
    {
        return new FormBody(enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withPassive(boolean passive)
    {
        return new FormBody(this.enabled, passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withMass(float mass)
    {
        return new FormBody(this.enabled, this.passive, mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withFriction(float friction)
    {
        return new FormBody(this.enabled, this.passive, this.mass, friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withRestitution(float restitution)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withLinearDamping(float linearDamping)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withAngularDamping(float angularDamping)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, angularDamping, this.gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withGravity(float gravity)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, gravity, this.asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withAsleep(boolean asleep)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, asleep, this.lockMove, this.lockSpin);
    }

    public FormBody withLockMove(int lockMove)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, lockMove, this.lockSpin);
    }

    public FormBody withLockSpin(int lockSpin)
    {
        return new FormBody(this.enabled, this.passive, this.mass, this.friction, this.restitution, this.linearDamping, this.angularDamping, this.gravity, this.asleep, this.lockMove, lockSpin);
    }

    public static int toggle(int mask, int axis, boolean locked)
    {
        return locked ? mask | axis : mask & ~axis;
    }

    public boolean isEmpty()
    {
        return this.equals(EMPTY);
    }
}
