package mchorse.bbs_mod.particles.vfx.runtime;

public class VfxRandom
{
    private long state;

    public VfxRandom()
    {
        this(1L);
    }

    public VfxRandom(long seed)
    {
        this.setSeed(seed);
    }

    public void setSeed(long seed)
    {
        this.state = seed == 0L ? 0x9E3779B97F4A7C15L : seed;
    }

    public long nextLong()
    {
        long z = (this.state += 0x9E3779B97F4A7C15L);

        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;

        return z ^ (z >>> 31);
    }

    public float nextFloat()
    {
        return (this.nextLong() >>> 40) * (1.0F / (1 << 24));
    }

    public float nextSigned()
    {
        return this.nextFloat() * 2.0F - 1.0F;
    }

    public float nextRange(float min, float max)
    {
        return min + (max - min) * this.nextFloat();
    }

    public float nextGaussianApprox()
    {
        return (this.nextFloat() + this.nextFloat() - 1.0F);
    }
}
