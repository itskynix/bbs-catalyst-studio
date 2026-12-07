package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.MapType;

public class VfxBurst
{
    public float time = 0F;
    public int count = 20;
    public int cycles = 1;
    public float interval = 1F;
    public float probability = 1F;

    public VfxBurst()
    {}

    public VfxBurst(float time, int count, int cycles, float interval, float probability)
    {
        this.time = Math.max(0F, time);
        this.count = Math.max(1, count);
        this.cycles = Math.max(1, cycles);
        this.interval = Math.max(0.01F, interval);
        this.probability = Math.max(0F, Math.min(1F, probability));
    }

    public VfxBurst copy()
    {
        return new VfxBurst(this.time, this.count, this.cycles, this.interval, this.probability);
    }

    public MapType toData()
    {
        MapType map = new MapType(false);

        map.putFloat("time", this.time);
        map.putInt("count", this.count);
        map.putInt("cycles", this.cycles);
        map.putFloat("interval", this.interval);
        map.putFloat("probability", this.probability);

        return map;
    }

    public static VfxBurst fromData(MapType data)
    {
        if (data == null)
        {
            return new VfxBurst();
        }

        return new VfxBurst(
            data.getFloat("time", 0F),
            data.getInt("count", 20),
            data.getInt("cycles", 1),
            data.getFloat("interval", 1F),
            data.getFloat("probability", 1F)
        );
    }
}
