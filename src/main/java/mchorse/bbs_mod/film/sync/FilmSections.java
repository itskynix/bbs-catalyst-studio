package mchorse.bbs_mod.film.sync;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.core.StableIds;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class FilmSections
{
    public static final String ORDER = "order:replays";
    public static final String REPLAY = "replay:";
    public static final String KEY = "key:";
    public static final String TIME_SPENT = KEY + "time_spent_active";

    private static final String REPLAYS_KEY = "replays";

    private FilmSections()
    {}

    public static boolean isLocal(String section)
    {
        return section.equals(TIME_SPENT);
    }

    public static boolean isReplay(String section)
    {
        return section.startsWith(REPLAY);
    }

    public static String replayId(String section)
    {
        return section.substring(REPLAY.length());
    }

    public static Map<String, BaseType> split(MapType film)
    {
        Map<String, BaseType> sections = new LinkedHashMap<>();

        for (String key : film.keys())
        {
            BaseType value = film.get(key);

            if (key.equals(REPLAYS_KEY) && value.isList() && hasStableIds(value.asList()))
            {
                ListType order = new ListType();

                for (BaseType replay : value.asList())
                {
                    String id = replay.asMap().getString(StableIds.KEY);

                    sections.put(REPLAY + id, replay.copy());
                    order.add(new StringType(id));
                }

                sections.put(ORDER, order);
            }
            else
            {
                sections.put(KEY + key, value.copy());
            }
        }

        return sections;
    }

    public static MapType merge(Map<String, BaseType> sections)
    {
        MapType film = new MapType();
        BaseType order = sections.get(ORDER);

        for (Map.Entry<String, BaseType> entry : sections.entrySet())
        {
            if (entry.getKey().startsWith(KEY))
            {
                film.put(entry.getKey().substring(KEY.length()), entry.getValue().copy());
            }
        }

        if (order != null && order.isList())
        {
            ListType replays = new ListType();

            for (BaseType id : orderedIds(order.asList(), sections))
            {
                replays.add(sections.get(REPLAY + id.asString()).copy());
            }

            film.put(REPLAYS_KEY, replays);
        }

        return film;
    }

    public static List<String> orderedIdList(BaseType order, Map<String, BaseType> sections)
    {
        List<String> ids = new ArrayList<>();

        if (order != null && order.isList())
        {
            for (BaseType id : orderedIds(order.asList(), sections))
            {
                ids.add(id.asString());
            }
        }

        return ids;
    }

    private static List<BaseType> orderedIds(ListType order, Map<String, BaseType> sections)
    {
        List<BaseType> ids = new ArrayList<>();
        List<String> seen = new ArrayList<>();

        for (BaseType id : order)
        {
            String value = id.asString();

            if (sections.containsKey(REPLAY + value) && !seen.contains(value))
            {
                ids.add(id);
                seen.add(value);
            }
        }

        for (String section : sections.keySet())
        {
            if (isReplay(section) && !seen.contains(replayId(section)))
            {
                ids.add(new StringType(replayId(section)));
                seen.add(replayId(section));
            }
        }

        return ids;
    }

    private static boolean hasStableIds(ListType replays)
    {
        List<String> seen = new ArrayList<>();

        for (BaseType replay : replays)
        {
            if (!replay.isMap())
            {
                return false;
            }

            String id = replay.asMap().getString(StableIds.KEY);

            if (!StableIds.isStableId(id) || seen.contains(id))
            {
                return false;
            }

            seen.add(id);
        }

        return true;
    }
}
