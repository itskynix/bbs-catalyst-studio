package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class SwingWindow
{
    private float deltaTime = PhysicsWorld.TICK;

    public void setDeltaTime(float deltaTime)
    {
        if (!Float.isFinite(deltaTime) || deltaTime <= 0F) throw new IllegalArgumentException("Invalid physics step");
        this.deltaTime = deltaTime;
    }

    private static final int TICKS = 4;

    private final Vector3f[] positions = new Vector3f[TICKS + 1];
    private final Quaternionf[] rotations = new Quaternionf[TICKS + 1];

    private final Quaternionf delta = new Quaternionf();
    private final Vector3f linear = new Vector3f();
    private final Vector3f angular = new Vector3f();
    private final Vec3 scratchLinear = new Vec3();
    private final Vec3 scratchAngular = new Vec3();

    private int written;

    public SwingWindow()
    {
        for (int i = 0; i < this.positions.length; i++)
        {
            this.positions[i] = new Vector3f();
            this.rotations[i] = new Quaternionf();
        }
    }

    public void clear()
    {
        this.written = 0;
    }

    public void remember(RigMemory memory)
    {
        memory.write(this.written);

        for (int i = 0; i < this.positions.length; i++)
        {
            memory.write(this.positions[i]).write(this.rotations[i]);
        }
    }

    public void recall(RigMemory memory)
    {
        this.written = memory.readInt();

        for (int i = 0; i < this.positions.length; i++)
        {
            memory.read(this.positions[i]);
            memory.read(this.rotations[i]);
        }
    }

    public void push(RVec3 position, Quat rotation)
    {
        int at = this.written % this.positions.length;

        this.positions[at].set((float) position.xx(), (float) position.yy(), (float) position.zz());
        this.rotations[at].set(rotation.getX(), rotation.getY(), rotation.getZ(), rotation.getW());

        this.written++;
    }

    public boolean release(BodyInterface bodies, int id)
    {
        int pairs = Math.min(this.written - 1, TICKS);

        if (pairs < 1)
        {
            return false;
        }

        float fastest = 0F;
        float quickest = 0F;

        this.linear.zero();
        this.angular.zero();

        for (int i = 0; i < pairs; i++)
        {
            int to = (this.written - 1 - i) % this.positions.length;
            int from = (this.written - 2 - i) % this.positions.length;

            float x = (this.positions[to].x - this.positions[from].x) / this.deltaTime;
            float y = (this.positions[to].y - this.positions[from].y) / this.deltaTime;
            float z = (this.positions[to].z - this.positions[from].z) / this.deltaTime;
            float speed = (float) Math.sqrt(x * x + y * y + z * z);

            if (speed > fastest)
            {
                fastest = speed;

                this.linear.set(x, y, z);
            }

            this.delta.set(this.rotations[from].x, this.rotations[from].y, this.rotations[from].z, this.rotations[from].w).conjugate();
            this.rotations[to].mul(this.delta, this.delta);

            if (this.delta.w < 0F)
            {
                this.delta.set(-this.delta.x, -this.delta.y, -this.delta.z, -this.delta.w);
            }

            float w = Math.min(this.delta.w, 1F);
            float sinHalfSquared = 1F - w * w;

            if (sinHalfSquared <= 1e-12F)
            {
                continue;
            }

            float spin = 2F * (float) Math.acos(w) / this.deltaTime;

            if (spin > quickest)
            {
                float invSinHalf = (float) (1D / Math.sqrt(sinHalfSquared));

                quickest = spin;

                this.angular.set(this.delta.x * invSinHalf, this.delta.y * invSinHalf, this.delta.z * invSinHalf).mul(spin);
            }
        }

        if (fastest <= 0F && quickest <= 0F)
        {
            return false;
        }

        float maxSpeed = BodyDrive.MAX_PULL_SPEED * PhysicsWorld.TICK / this.deltaTime;
        float maxSpin = BodyDrive.MAX_PULL_SPIN * PhysicsWorld.TICK / this.deltaTime;
        if (fastest > maxSpeed)
        {
            this.linear.mul(maxSpeed / fastest);
        }

        if (quickest > maxSpin)
        {
            this.angular.mul(maxSpin / quickest);
        }

        this.scratchLinear.set(this.linear.x, this.linear.y, this.linear.z);
        this.scratchAngular.set(this.angular.x, this.angular.y, this.angular.z);

        if (!PhysicsMath.finite(this.scratchLinear) || !PhysicsMath.finite(this.scratchAngular))
        {
            return false;
        }

        bodies.setLinearAndAngularVelocity(id, this.scratchLinear, this.scratchAngular);
        bodies.activateBody(id);

        return true;
    }

    public String describe()
    {
        return "linear (" + this.linear.x + ", " + this.linear.y + ", " + this.linear.z
            + "), angular (" + this.angular.x + ", " + this.angular.y + ", " + this.angular.z + ")";
    }
}
