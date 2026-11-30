package mchorse.bbs_mod.physics.chain;

import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ChainState
{
    private static final int STRIDE = 7;

    private final int segments;

    private final float[] previous;
    private final float[] current;

    private boolean known;

    public ChainState(int segments)
    {
        this.segments = segments;
        this.previous = new float[segments * STRIDE];
        this.current = new float[segments * STRIDE];
    }

    public int getSegments()
    {
        return this.segments;
    }

    public boolean isKnown()
    {
        return this.known;
    }

    public void stage(int segment, Vector3f position, Quaternionf rotation)
    {
        int at = segment * STRIDE;

        this.current[at] = position.x;
        this.current[at + 1] = position.y;
        this.current[at + 2] = position.z;
        this.current[at + 3] = rotation.x;
        this.current[at + 4] = rotation.y;
        this.current[at + 5] = rotation.z;
        this.current[at + 6] = rotation.w;
    }

    public void push(boolean teleport)
    {
        if (teleport || !this.known)
        {
            System.arraycopy(this.current, 0, this.previous, 0, this.current.length);
        }

        this.known = true;
    }

    public void roll()
    {
        System.arraycopy(this.current, 0, this.previous, 0, this.current.length);
    }

    public void setUnsimulated()
    {
        this.known = false;
    }

    public void getPosition(int segment, float transition, Vector3f out)
    {
        int at = segment * STRIDE;

        out.set(
            lerp(this.previous[at], this.current[at], transition),
            lerp(this.previous[at + 1], this.current[at + 1], transition),
            lerp(this.previous[at + 2], this.current[at + 2], transition));
    }

    public void getRotation(int segment, float transition, Quaternionf out)
    {
        int at = segment * STRIDE + 3;

        out.set(this.previous[at], this.previous[at + 1], this.previous[at + 2], this.previous[at + 3]);

        if (out.lengthSquared() < 1e-6F)
        {
            out.identity();
        }

        Quaternionf target = new Quaternionf(this.current[at], this.current[at + 1], this.current[at + 2], this.current[at + 3]);

        if (target.lengthSquared() < 1e-6F)
        {
            target.identity();
        }

        out.slerp(target, transition);
    }

    private static float lerp(float a, float b, float x)
    {
        return a + (b - a) * x;
    }
}
