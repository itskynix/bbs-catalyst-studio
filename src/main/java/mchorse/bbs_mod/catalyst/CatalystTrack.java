package mchorse.bbs_mod.catalyst;

import mchorse.bbs_mod.data.types.MapType;

public class CatalystTrack
{
    public boolean locked = false;
    public boolean muted = false;
    public boolean solo = false;

    public MapType toData()
    {
        MapType data = new MapType();

        data.putBool("locked", this.locked);
        data.putBool("muted", this.muted);
        data.putBool("solo", this.solo);

        return data;
    }

    public void fromData(MapType data)
    {
        if (data == null)
        {
            return;
        }

        if (data.has("locked")) this.locked = data.getBool("locked");
        if (data.has("muted")) this.muted = data.getBool("muted");
        if (data.has("solo")) this.solo = data.getBool("solo");
    }
}
