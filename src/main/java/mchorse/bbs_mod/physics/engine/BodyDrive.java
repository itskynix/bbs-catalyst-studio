package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.Vec3;
import org.joml.Quaternionf;

public final class BodyDrive
{
    private float deltaTime = PhysicsWorld.TICK;

    public void setDeltaTime(float deltaTime)
    {
        if (!Float.isFinite(deltaTime) || deltaTime <= 0F) throw new IllegalArgumentException("Invalid physics step");
        this.deltaTime = deltaTime;
    }

    static final float MAX_PULL_SPEED = 60F;

    static final float MAX_PULL_SPIN = 20F;

    private final RVec3 currentPosition = new RVec3();
    private final Quat currentRotation = new Quat();
    private final Quaternionf target = new Quaternionf();
    private final Quaternionf delta = new Quaternionf();
    private final Vec3 linear = new Vec3();
    private final Vec3 angular = new Vec3();

    public boolean apply(BodyInterface bodies, int id, RVec3 position, Quat rotation, float authority)
    {
        return this.apply(bodies, id, position,
            rotation.getX(), rotation.getY(), rotation.getZ(), rotation.getW(), authority);
    }

    public boolean apply(BodyInterface bodies, int id, RVec3 position, Quaternionf rotation, float authority)
    {
        return this.apply(bodies, id, position, rotation.x, rotation.y, rotation.z, rotation.w, authority);
    }

    private boolean apply(BodyInterface bodies, int id, RVec3 position, float qx, float qy, float qz, float qw, float authority)
    {
        bodies.getPositionAndRotation(id, this.currentPosition, this.currentRotation);

        Vec3 velocity = bodies.getLinearVelocity(id);
        Vec3 spin = bodies.getAngularVelocity(id);

        float homeX = (float) (position.xx() - this.currentPosition.xx()) / this.deltaTime;
        float homeY = (float) (position.yy() - this.currentPosition.yy()) / this.deltaTime;
        float homeZ = (float) (position.zz() - this.currentPosition.zz()) / this.deltaTime;
        float homeSpeed = (float) Math.sqrt(homeX * homeX + homeY * homeY + homeZ * homeZ);

        float maxSpeed = MAX_PULL_SPEED * PhysicsWorld.TICK / this.deltaTime;
        if (homeSpeed > maxSpeed)
        {
            float scale = maxSpeed / homeSpeed;

            homeX *= scale;
            homeY *= scale;
            homeZ *= scale;
        }

        this.linear.set(
            PhysicsMath.mix(velocity.getX(), homeX, authority),
            PhysicsMath.mix(velocity.getY(), homeY, authority),
            PhysicsMath.mix(velocity.getZ(), homeZ, authority));

        this.target.set(qx, qy, qz, qw).normalize();
        this.delta.set(this.currentRotation.getX(), this.currentRotation.getY(), this.currentRotation.getZ(), this.currentRotation.getW()).conjugate();
        this.target.mul(this.delta, this.delta);

        if (this.delta.w < 0F)
        {
            this.delta.set(-this.delta.x, -this.delta.y, -this.delta.z, -this.delta.w);
        }

        float w = Math.min(this.delta.w, 1F);
        float sinHalfSquared = 1F - w * w;
        float speed = 0F;
        float axisX = 0F;
        float axisY = 0F;
        float axisZ = 0F;

        if (sinHalfSquared > 1e-12F)
        {
            float invSinHalf = (float) (1D / Math.sqrt(sinHalfSquared));

            speed = Math.min(2F * (float) Math.acos(w) / this.deltaTime, MAX_PULL_SPIN * PhysicsWorld.TICK / this.deltaTime);
            axisX = this.delta.x * invSinHalf;
            axisY = this.delta.y * invSinHalf;
            axisZ = this.delta.z * invSinHalf;
        }

        this.angular.set(
            PhysicsMath.mix(spin.getX(), axisX * speed, authority),
            PhysicsMath.mix(spin.getY(), axisY * speed, authority),
            PhysicsMath.mix(spin.getZ(), axisZ * speed, authority));

        if (!PhysicsMath.finite(this.linear) || !PhysicsMath.finite(this.angular))
        {
            return false;
        }

        bodies.setLinearAndAngularVelocity(id, this.linear, this.angular);

        bodies.activateBody(id);

        return true;
    }

    public String describe()
    {
        return "linear (" + this.linear.getX() + ", " + this.linear.getY() + ", " + this.linear.getZ()
            + "), angular (" + this.angular.getX() + ", " + this.angular.getY() + ", " + this.angular.getZ() + ")";
    }
}
