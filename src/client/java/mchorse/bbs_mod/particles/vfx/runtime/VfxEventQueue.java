package mchorse.bbs_mod.particles.vfx.runtime;

public class VfxEventQueue
{
    public static final int MAX_EVENTS = 1024;

    public final String[] targetEmitterId = new String[MAX_EVENTS];
    public final double[] x = new double[MAX_EVENTS];
    public final double[] y = new double[MAX_EVENTS];
    public final double[] z = new double[MAX_EVENTS];
    public final float[] vx = new float[MAX_EVENTS];
    public final float[] vy = new float[MAX_EVENTS];
    public final float[] vz = new float[MAX_EVENTS];
    public final int[] count = new int[MAX_EVENTS];
    public final float[] inheritVel = new float[MAX_EVENTS];

    public int size = 0;

    public void push(String targetId, double px, double py, double pz, float velX, float velY, float velZ, int spawnCount, float inheritVelocity)
    {
        if (this.size >= MAX_EVENTS || targetId == null || targetId.isEmpty() || spawnCount <= 0)
        {
            return;
        }

        int i = this.size++;

        this.targetEmitterId[i] = targetId;
        this.x[i] = px;
        this.y[i] = py;
        this.z[i] = pz;
        this.vx[i] = velX;
        this.vy[i] = velY;
        this.vz[i] = velZ;
        this.count[i] = spawnCount;
        this.inheritVel[i] = inheritVelocity;
    }

    public void clear()
    {
        for (int i = 0; i < this.size; i++)
        {
            this.targetEmitterId[i] = null;
        }

        this.size = 0;
    }
}
