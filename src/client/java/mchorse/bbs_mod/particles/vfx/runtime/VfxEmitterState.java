package mchorse.bbs_mod.particles.vfx.runtime;

import mchorse.bbs_mod.particles.vfx.data.VfxBurst;
import mchorse.bbs_mod.particles.vfx.data.VfxEmitter;

import java.util.Arrays;

public class VfxEmitterState
{
    public final VfxEmitter emitter;

    public int capacity;
    public int count;

    public double[] posX;
    public double[] posY;
    public double[] posZ;
    public double[] prevX;
    public double[] prevY;
    public double[] prevZ;

    public float[] velX;
    public float[] velY;
    public float[] velZ;

    public float[] age;
    public float[] lifetime;

    public float[] size;
    public float[] initSize;
    public float[] rot;
    public float[] prevRot;
    public float[] angVel;

    public float[] r;
    public float[] g;
    public float[] b;
    public float[] a;
    public float[] initR;
    public float[] initG;
    public float[] initB;
    public float[] initA;

    public float[] rand1;
    public float[] rand2;
    public int[] flipbookFrame;

    public int trailCap;
    public double[] trailX;
    public double[] trailY;
    public double[] trailZ;
    public int[] trailHead;
    public int[] trailCount;

    public boolean initialized;
    public float emitterAge;
    public float spawnAccumulator;
    public int[] burstCyclesDone = new int[0];
    public float[] burstNextTime = new float[0];

    public VfxEmitterState(VfxEmitter emitter)
    {
        this.emitter = emitter;
    }

    public void ensureCapacity(int targetCapacity, int trailLen)
    {
        int cap = Math.max(1, targetCapacity);
        boolean needTrail = this.emitter.renderMode == VfxEmitter.RenderMode.TRAIL;
        int desiredTrail = needTrail ? Math.max(2, Math.min(64, trailLen)) : 0;

        if (this.capacity != cap)
        {
            this.capacity = cap;
            this.posX = new double[cap];
            this.posY = new double[cap];
            this.posZ = new double[cap];
            this.prevX = new double[cap];
            this.prevY = new double[cap];
            this.prevZ = new double[cap];

            this.velX = new float[cap];
            this.velY = new float[cap];
            this.velZ = new float[cap];

            this.age = new float[cap];
            this.lifetime = new float[cap];

            this.size = new float[cap];
            this.initSize = new float[cap];
            this.rot = new float[cap];
            this.prevRot = new float[cap];
            this.angVel = new float[cap];

            this.r = new float[cap];
            this.g = new float[cap];
            this.b = new float[cap];
            this.a = new float[cap];
            this.initR = new float[cap];
            this.initG = new float[cap];
            this.initB = new float[cap];
            this.initA = new float[cap];

            this.rand1 = new float[cap];
            this.rand2 = new float[cap];
            this.flipbookFrame = new int[cap];
            this.count = Math.min(this.count, cap);
        }

        if (needTrail && (this.trailX == null || this.trailCap != desiredTrail || this.trailHead.length != cap))
        {
            this.trailCap = desiredTrail;
            this.trailX = new double[cap * desiredTrail];
            this.trailY = new double[cap * desiredTrail];
            this.trailZ = new double[cap * desiredTrail];
            this.trailHead = new int[cap];
            this.trailCount = new int[cap];
        }
        else if (!needTrail)
        {
            this.trailCap = 0;
            this.trailX = null;
            this.trailY = null;
            this.trailZ = null;
            this.trailHead = null;
            this.trailCount = null;
        }

        int burstCount = this.emitter.bursts.size();

        if (this.burstCyclesDone.length != burstCount)
        {
            this.burstCyclesDone = new int[burstCount];
            this.burstNextTime = new float[burstCount];
        }

        for (int i = 0; i < burstCount; i++)
        {
            VfxBurst b = this.emitter.bursts.get(i);

            if (this.burstCyclesDone[i] == 0)
            {
                this.burstNextTime[i] = b.time;
            }
        }
    }

    public void resetLifecycle()
    {
        this.count = 0;
        this.emitterAge = 0F;
        this.spawnAccumulator = 0F;
        this.initialized = false;
        Arrays.fill(this.burstCyclesDone, 0);

        for (int i = 0; i < this.emitter.bursts.size() && i < this.burstNextTime.length; i++)
        {
            this.burstNextTime[i] = this.emitter.bursts.get(i).time;
        }
    }

    public int allocateParticle()
    {
        if (this.count >= this.capacity)
        {
            return -1;
        }

        int idx = this.count++;

        if (this.trailHead != null)
        {
            this.trailHead[idx] = 0;
            this.trailCount[idx] = 0;
        }

        return idx;
    }

    public void pushTrailPoint(int idx, double x, double y, double z)
    {
        if (this.trailX == null || this.trailCap <= 0)
        {
            return;
        }

        int base = idx * this.trailCap;
        int head = this.trailHead[idx];

        this.trailX[base + head] = x;
        this.trailY[base + head] = y;
        this.trailZ[base + head] = z;

        this.trailHead[idx] = (head + 1) % this.trailCap;

        if (this.trailCount[idx] < this.trailCap)
        {
            this.trailCount[idx]++;
        }
    }

    public void swapRemove(int i)
    {
        int last = --this.count;

        if (i == last || last < 0)
        {
            return;
        }

        this.posX[i] = this.posX[last];
        this.posY[i] = this.posY[last];
        this.posZ[i] = this.posZ[last];
        this.prevX[i] = this.prevX[last];
        this.prevY[i] = this.prevY[last];
        this.prevZ[i] = this.prevZ[last];

        this.velX[i] = this.velX[last];
        this.velY[i] = this.velY[last];
        this.velZ[i] = this.velZ[last];

        this.age[i] = this.age[last];
        this.lifetime[i] = this.lifetime[last];

        this.size[i] = this.size[last];
        this.initSize[i] = this.initSize[last];
        this.rot[i] = this.rot[last];
        this.prevRot[i] = this.prevRot[last];
        this.angVel[i] = this.angVel[last];

        this.r[i] = this.r[last];
        this.g[i] = this.g[last];
        this.b[i] = this.b[last];
        this.a[i] = this.a[last];
        this.initR[i] = this.initR[last];
        this.initG[i] = this.initG[last];
        this.initB[i] = this.initB[last];
        this.initA[i] = this.initA[last];

        this.rand1[i] = this.rand1[last];
        this.rand2[i] = this.rand2[last];
        this.flipbookFrame[i] = this.flipbookFrame[last];

        if (this.trailX != null)
        {
            int dstBase = i * this.trailCap;
            int srcBase = last * this.trailCap;

            System.arraycopy(this.trailX, srcBase, this.trailX, dstBase, this.trailCap);
            System.arraycopy(this.trailY, srcBase, this.trailY, dstBase, this.trailCap);
            System.arraycopy(this.trailZ, srcBase, this.trailZ, dstBase, this.trailCap);

            this.trailHead[i] = this.trailHead[last];
            this.trailCount[i] = this.trailCount[last];
        }
    }
}
