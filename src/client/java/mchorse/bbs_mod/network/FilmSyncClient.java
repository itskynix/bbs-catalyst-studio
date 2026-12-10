package mchorse.bbs_mod.network;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.sync.FilmHub;
import mchorse.bbs_mod.film.sync.FilmSections;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;

import java.util.HashMap;
import java.util.List;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

public class FilmSyncClient
{
    public static class Applied
    {
        public final Map<String, BaseType> sections = new LinkedHashMap<>();
        public int rejected;
        public String holder = "";
    }

    private static class State
    {
        public Map<String, BaseType> snapshot;
        public Map<String, Integer> revs;
        public final Map<String, BaseType> sent = new HashMap<>();
        public final Set<String> inflight = new HashSet<>();
        public final Map<String, Long> sentAt = new HashMap<>();

        public boolean ready()
        {
            return this.snapshot != null && this.revs != null;
        }

        public int rev(String section)
        {
            return this.revs.getOrDefault(section, 0);
        }
    }

    private static final Map<String, State> states = new HashMap<>();

    public static void reset()
    {
        states.clear();
    }

    private static State state(String film)
    {
        return states.computeIfAbsent(film, (id) -> new State());
    }

    public static void loaded(String film, MapType normalized)
    {
        State state = state(film);

        state.snapshot = FilmSections.split(normalized);
        log("loaded " + film + " sections=" + state.snapshot.size());
        state.sent.clear();
        state.inflight.clear();
    }

    public static void revisions(String film, MapType revs)
    {
        State state = state(film);

        state.revs = new HashMap<>();

        for (String key : revs.keys())
        {
            state.revs.put(key, revs.getInt(key));
        }
        log("revisions " + film + " count=" + state.revs.size());
    }

    private static List<String> serverOrder(String film)
    {
        State state = states.get(film);

        if (state == null || !state.ready() || !state.snapshot.containsKey(FilmSections.ORDER))
        {
            return null;
        }

        return FilmSections.orderedIdList(state.snapshot.get(FilmSections.ORDER), state.snapshot);
    }

    public static int toServer(Film film, int local)
    {
        if (film == null || local < 0)
        {
            return local;
        }

        List<String> order = serverOrder(film.getId());
        List<Replay> replays = film.replays.getList();

        if (order == null || local >= replays.size())
        {
            return local;
        }

        int index = order.indexOf(replays.get(local).getId());

        if (index >= 0)
        {
            return index;
        }

        index = order.size();

        for (int i = 0; i < local; i++)
        {
            if (!order.contains(replays.get(i).getId()))
            {
                index += 1;
            }
        }

        return index;
    }

    public static int toLocal(Film film, int server)
    {
        if (film == null || server < 0)
        {
            return server;
        }

        List<String> order = serverOrder(film.getId());

        if (order == null)
        {
            return server;
        }

        if (server >= order.size())
        {
            int extra = server - order.size();
            List<Replay> replays = film.replays.getList();

            for (int i = 0; i < replays.size(); i++)
            {
                if (!order.contains(replays.get(i).getId()) && extra-- == 0)
                {
                    return i;
                }
            }

            return -1;
        }

        Replay replay = film.replays.getById(order.get(server));

        return replay == null ? -1 : film.replays.getList().indexOf(replay);
    }

    private static void log(String message)
    {
        BBSMod.LOGGER.info("[BBS sync] " + message);
    }

    public static boolean isActive(String film)
    {
        State state = states.get(film);

        return state != null && state.ready();
    }

    public static void rebase(String film, MapType normalized, Iterable<String> sections)
    {
        State state = states.get(film);

        if (state == null || !state.ready())
        {
            return;
        }

        Map<String, BaseType> now = FilmSections.split(normalized);

        for (String section : sections)
        {
            BaseType data = now.get(section);

            if (data == null)
            {
                state.snapshot.remove(section);
            }
            else
            {
                state.snapshot.put(section, data);
            }
        }
    }

    public static boolean push(String film, MapType whole)
    {
        State state = states.get(film);

        if (state == null || !state.ready())
        {
            return false;
        }

        long time = System.currentTimeMillis();

        state.inflight.removeIf((section) -> time - state.sentAt.getOrDefault(section, 0L) > 10_000L);

        Map<String, BaseType> now = FilmSections.split(whole);
        ListType patches = new ListType();

        for (Map.Entry<String, BaseType> entry : now.entrySet())
        {
            BaseType old = state.snapshot.get(entry.getKey());

            if (!FilmSections.isLocal(entry.getKey()) && !state.inflight.contains(entry.getKey()) && (old == null || !BaseType.equals(old, entry.getValue())))
            {
                patches.add(patch(state, entry.getKey(), entry.getValue()));
            }
        }

        for (String key : state.snapshot.keySet())
        {
            if (!now.containsKey(key) && !key.equals(FilmSections.ORDER) && !FilmSections.isLocal(key) && !state.inflight.contains(key))
            {
                patches.add(patch(state, key, null));
            }
        }

        if (patches.size() == 0)
        {
            return false;
        }

        MapType request = new MapType();

        request.putString("film", film);
        request.put("patches", patches);

        log("push " + film + " patches=" + describe(patches));
        ClientNetwork.sendFilmPatch(request);

        return true;
    }

    private static MapType patch(State state, String section, BaseType data)
    {
        MapType patch = new MapType();

        patch.putString("section", section);
        patch.putInt("base", state.rev(section));

        if (data != null)
        {
            patch.put("data", data.copy());
        }

        state.inflight.add(section);
        state.sentAt.put(section, System.currentTimeMillis());
        state.sent.put(section, data == null ? null : data.copy());

        return patch;
    }

    public static Applied result(String film, ListType results)
    {
        Applied applied = new Applied();
        State state = states.get(film);

        if (state == null || !state.ready())
        {
            return applied;
        }

        for (BaseType entry : results)
        {
            MapType result = entry.asMap();
            String section = result.getString("section");
            FilmHub.Status status = FilmHub.Status.values()[Math.max(0, Math.min(result.getInt("status"), FilmHub.Status.values().length - 1))];
            BaseType data = result.has("data") ? result.get("data") : null;
            BaseType sent = state.sent.remove(section);

            log("result " + film + " " + section + " status=" + status + " rev=" + result.getInt("rev"));
            state.inflight.remove(section);
            state.revs.put(section, result.getInt("rev"));

            if (data == null)
            {
                state.snapshot.remove(section);
            }
            else
            {
                state.snapshot.put(section, data.copy());
            }

            if (status != FilmHub.Status.OK)
            {
                applied.rejected += 1;
                applied.holder = result.getString("holder", applied.holder);
                applied.sections.put(section, data);
            }
            else if (!sameData(sent, data))
            {
                applied.sections.put(section, data);
            }
        }

        return applied;
    }

    public static Applied broadcast(String film, ListType sections)
    {
        Applied applied = new Applied();
        State state = states.get(film);

        if (state == null || !state.ready())
        {
            return applied;
        }

        for (BaseType entry : sections)
        {
            MapType section = entry.asMap();
            String key = section.getString("section");
            BaseType data = section.has("data") ? section.get("data") : null;

            log("broadcast " + film + " " + key + " rev=" + section.getInt("rev") + " data=" + (data != null));
            state.revs.put(key, section.getInt("rev"));

            if (data == null)
            {
                state.snapshot.remove(key);
            }
            else
            {
                state.snapshot.put(key, data.copy());
            }

            applied.sections.put(key, data);
        }

        return applied;
    }

    private static String describe(ListType patches)
    {
        StringBuilder builder = new StringBuilder();

        for (BaseType patch : patches)
        {
            builder.append(patch.asMap().getString("section")).append("@").append(patch.asMap().getInt("base")).append(patch.asMap().has("data") ? "" : "-del").append(" ");
        }

        return builder.toString();
    }

    private static boolean sameData(BaseType a, BaseType b)
    {
        return a == null ? b == null : BaseType.equals(a, b);
    }
}
