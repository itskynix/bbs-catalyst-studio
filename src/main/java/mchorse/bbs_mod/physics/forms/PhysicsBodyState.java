package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import mchorse.bbs_mod.physics.engine.PoseFrame;
import org.joml.Vector3f;

public class PhysicsBodyState
{
    public final PoseFrame frame = new PoseFrame();
    private final Vector3f previousPosition = new Vector3f();
    private final Vector3f position = new Vector3f();

    private final Quaternionf previousRotation = new Quaternionf();
    private final Quaternionf rotation = new Quaternionf();

    private float previousAuthority = 1F;
    private float authority = 1F;

    private boolean simulated;

    private final Matrix4f walkParentFrame = new Matrix4f();

    public void set(Vector3f position, Quaternionf rotation, float authority, boolean teleport)
    {
        this.previousPosition.set(this.position);
        this.previousRotation.set(this.rotation);
        this.previousAuthority = this.authority;

        this.position.set(position);
        this.rotation.set(rotation);
        this.authority = authority;

        if (teleport || !this.simulated)
        {
            this.previousPosition.set(this.position);
            this.previousRotation.set(this.rotation);
            this.previousAuthority = this.authority;
        }

        this.simulated = true;
    }

    public float getWeight(float transition)
    {
        float value = this.previousAuthority + (this.authority - this.previousAuthority) * transition;

        return MathUtils.clamp(1F - value, 0F, 1F);
    }

    public void setUnsimulated()
    {
        this.simulated = false;
    }

    public boolean isSimulated()
    {
        return this.simulated;
    }

    public void captureWalkParentFrame(Matrix4f frame)
    {
        this.walkParentFrame.set(frame);
    }

    public Matrix4f getWalkParentFrame()
    {
        return this.walkParentFrame;
    }

    public Vector3f getPosition(float transition, Vector3f out)
    {
        return this.frame.position(this.previousPosition, this.position, transition, out);
    }

    public Quaternionf getRotation(float transition, Quaternionf out)
    {
        return this.frame.rotation(this.previousRotation, this.rotation, transition, out);
    }
}
