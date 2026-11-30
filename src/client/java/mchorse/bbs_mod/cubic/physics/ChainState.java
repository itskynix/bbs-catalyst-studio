package mchorse.bbs_mod.cubic.physics;

import org.joml.Quaternionf;
import org.joml.Vector3f;

class ChainState
{
    public int lastAge = Integer.MIN_VALUE;
    public Vector3f anchor = new Vector3f();
    public Quaternionf anchorRotation = new Quaternionf();
    public float renderAlpha;
    public Vector3f[] pos;
    public Vector3f[] prev;

    public Vector3f[] settledLocal;
    public Vector3f[] settledPrevLocal;

    public Vector3f[] render;

    public Vector3f[] poseLocal;

    public ChainState copy()
    {
        ChainState copy = new ChainState();

        copy.lastAge = this.lastAge;
        copy.anchor.set(this.anchor);
        copy.anchorRotation.set(this.anchorRotation);
        copy.renderAlpha = this.renderAlpha;
        copy.pos = copyPoints(this.pos);
        copy.prev = copyPoints(this.prev);
        copy.settledLocal = copyPoints(this.settledLocal);
        copy.settledPrevLocal = copyPoints(this.settledPrevLocal);
        copy.render = copyPoints(this.render);
        copy.poseLocal = copyPoints(this.poseLocal);

        return copy;
    }

    private static Vector3f[] copyPoints(Vector3f[] points)
    {
        if (points == null)
        {
            return null;
        }

        Vector3f[] copy = new Vector3f[points.length];

        for (int i = 0; i < points.length; i++)
        {
            copy[i] = new Vector3f(points[i]);
        }

        return copy;
    }
}
