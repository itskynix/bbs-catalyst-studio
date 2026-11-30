package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import org.joml.Vector3f;

public class SceneImpulse
{
    private final float x;
    private final float y;
    private final float z;

    private final float radius;
    private final float strength;

    private final Vector3f direction;

    private final Vector3f velocity = new Vector3f();
    private final Vec3 scratch = new Vec3();

    protected SceneImpulse(float x, float y, float z, float radius, float strength, Vector3f direction)
    {
        this.x = x;
        this.y = y;
        this.z = z;
        this.radius = radius;
        this.strength = strength;
        this.direction = direction;
    }

    public static SceneImpulse of(float x, float y, float z, float radius, float strength, Vector3f direction)
    {
        if (!(radius > 0F) || strength == 0F || !Float.isFinite(strength)
            || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
        {
            return null;
        }

        if (direction != null)
        {
            if (direction.lengthSquared() < 1.0e-12F || !direction.isFinite())
            {
                return null;
            }

            direction = new Vector3f(direction).normalize();
        }

        return new SceneImpulse(x, y, z, radius, strength, direction);
    }

    public boolean velocityAt(float px, float py, float pz, Vector3f out)
    {
        float dx = px - this.x;
        float dy = py - this.y;
        float dz = pz - this.z;
        float distance = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (distance >= this.radius)
        {
            return false;
        }

        float scale = this.strength * (1F - distance / this.radius);

        if (this.direction != null)
        {
            out.set(this.direction).mul(scale);

            return true;
        }

        if (distance < 1.0e-6F)
        {
            out.set(0F, scale, 0F);

            return true;
        }

        out.set(dx / distance * scale, dy / distance * scale, dz / distance * scale);

        return true;
    }

    public void apply(BodyInterface bodies, int id)
    {
        if (bodies.getMotionType(id) != EMotionType.Dynamic)
        {
            return;
        }

        RVec3 position = bodies.getCenterOfMassPosition(id);

        if (!this.velocityAt((float) position.xx(), (float) position.yy(), (float) position.zz(), this.velocity))
        {
            return;
        }

        Vec3 current = bodies.getLinearVelocity(id);

        this.scratch.set(
            current.getX() + this.velocity.x,
            current.getY() + this.velocity.y,
            current.getZ() + this.velocity.z);

        bodies.setLinearVelocity(id, this.scratch);

        bodies.activateBody(id);
    }
}
