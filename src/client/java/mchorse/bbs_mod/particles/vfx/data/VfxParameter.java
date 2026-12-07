package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.MapType;

public class VfxParameter
{
    public int slot = 1;
    public String name = "Param";
    public float defaultValue = 1F;
    public float min = 0F;
    public float max = 10F;

    public VfxParameter()
    {}

    public VfxParameter(int slot, String name, float defaultValue, float min, float max)
    {
        this.slot = Math.max(1, Math.min(6, slot));
        this.name = name;
        this.defaultValue = defaultValue;
        this.min = min;
        this.max = max;
    }

    public VfxParameter copy()
    {
        return new VfxParameter(this.slot, this.name, this.defaultValue, this.min, this.max);
    }

    public MapType toData()
    {
        MapType map = new MapType(false);

        map.putInt("slot", Math.max(1, Math.min(6, this.slot)));
        map.putString("name", this.name);
        map.putFloat("default", this.defaultValue);
        map.putFloat("min", this.min);
        map.putFloat("max", this.max);

        return map;
    }

    public static VfxParameter fromData(MapType data)
    {
        if (data == null)
        {
            return new VfxParameter();
        }

        return new VfxParameter(
            data.getInt("slot", 1),
            data.getString("name", "Param"),
            data.getFloat("default", 1F),
            data.getFloat("min", 0F),
            data.getFloat("max", 10F)
        );
    }
}
