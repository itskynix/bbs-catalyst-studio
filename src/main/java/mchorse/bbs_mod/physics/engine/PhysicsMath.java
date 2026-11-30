package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.Vec3;
import org.joml.Vector3f;

public final class PhysicsMath
{
    public static final Vec3 ZERO = new Vec3(0F, 0F, 0F);

    private PhysicsMath()
    {}

    public static float mix(float physics, float animated, float authority)
    {
        return physics + (animated - physics) * authority;
    }

    public static float grip(float authority)
    {
        return authority * authority;
    }

    private static final float DAMPING_CEILING = 0.95F;

    private static float damping(float knob, int pieces)
    {
        float loss = Math.min(Math.max(knob, 0F), DAMPING_CEILING);

        if (loss <= 0F)
        {
            return 0F;
        }

        int count = Math.max(1, pieces);

        float perPiece = (float) Math.pow(1F - loss, 1D / count);

        return (1F - perPiece) * count / PhysicsWorld.TICK;
    }

    public static float bodyDamping(float knob, int steps)
    {
        return damping(knob, steps);
    }

    public static float softDamping(float knob, int steps, int iterations)
    {
        return damping(knob, steps * Math.max(1, iterations));
    }

    public static boolean finite(Vec3 velocity)
    {
        return Float.isFinite(velocity.getX()) && Float.isFinite(velocity.getY()) && Float.isFinite(velocity.getZ());
    }

    public static boolean finite(Vector3f point)
    {
        return Float.isFinite(point.x) && Float.isFinite(point.y) && Float.isFinite(point.z);
    }

    public static boolean finite(double value)
    {
        return !Double.isNaN(value) && !Double.isInfinite(value);
    }

    public static Vector3f perpendicular(Vector3f axis)
    {
        Vector3f helper = Math.abs(axis.y) < 0.9F ? new Vector3f(0F, 1F, 0F) : new Vector3f(1F, 0F, 0F);
        Vector3f plane = helper.cross(axis, new Vector3f());

        if (plane.lengthSquared() < 1e-12F)
        {
            return new Vector3f(1F, 0F, 0F);
        }

        return plane.normalize();
    }
}
