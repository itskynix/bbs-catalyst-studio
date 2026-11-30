package mchorse.bbs_mod.data.migration;

import mchorse.bbs_mod.data.types.MapType;

public class SaveVersion
{
    public static final String KEY = "bbs_version";

    public static final int CURRENT = 2;

    public static final int LEGACY = 0;

    public static int read(MapType data)
    {
        return data == null ? LEGACY : data.getInt(KEY, LEGACY);
    }

    public static void stamp(MapType data)
    {
        if (data != null)
        {
            data.putInt(KEY, CURRENT);
        }
    }
}
