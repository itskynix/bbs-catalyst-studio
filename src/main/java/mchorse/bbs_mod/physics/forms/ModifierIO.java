package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

public final class ModifierIO
{
    public static final String KEY_ENABLED = "enabled";

    private ModifierIO()
    {}

    public static boolean isEnabled(BaseType data)
    {
        return data instanceof MapType map && map.getBool(KEY_ENABLED);
    }

    public static void putEnabled(MapType map, boolean enabled)
    {
        if (enabled)
        {
            map.putBool(KEY_ENABLED, true);
        }
    }

    public static boolean hasAny(BaseType data, String[] keys)
    {
        if (!(data instanceof MapType map))
        {
            return false;
        }

        for (String key : keys)
        {
            if (map.has(key))
            {
                return true;
            }
        }

        return false;
    }

    public static void putFloat(MapType map, String key, float value, float fallback)
    {
        if (value != fallback)
        {
            map.putFloat(key, value);
        }
    }

    public static void putFlag(MapType map, String key, boolean value)
    {
        if (value)
        {
            map.putBool(key, true);
        }
    }

    public static Set<String> readNames(MapType map, String key)
    {
        Set<String> names = new LinkedHashSet<>();

        if (!map.has(key, BaseType.TYPE_LIST))
        {
            return names;
        }

        ListType list = map.getList(key);

        for (int i = 0; i < list.size(); i++)
        {
            String name = list.getString(i);

            if (!name.isEmpty())
            {
                names.add(name);
            }
        }

        return names;
    }

    public static void putNames(MapType map, String key, Collection<String> names)
    {
        if (names.isEmpty())
        {
            return;
        }

        ListType list = new ListType();

        for (String name : names)
        {
            list.addString(name);
        }

        map.put(key, list);
    }
}
