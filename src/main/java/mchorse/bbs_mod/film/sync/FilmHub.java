package mchorse.bbs_mod.film.sync;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.data.types.StringType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FilmHub
{
    public static final long CLAIM_MILLIS = 20_000L;

    public enum Status
    {
        OK, CONFLICT, LOCKED
    }

    public interface Store
    {
        MapType load(String film);

        boolean save(String film, MapType data);
    }

    public interface Guard
    {
        UUID holder(String film, String section);
    }

    public static class Patch
    {
        public final String section;
        public final int baseRev;
        public final BaseType data;

        public Patch(String section, int baseRev, BaseType data)
        {
            this.section = section;
            this.baseRev = baseRev;
            this.data = data;
        }
    }

    public static class Result
    {
        public final String section;
        public final Status status;
        public final int rev;
        public final BaseType data;
        public final UUID holder;

        public Result(String section, Status status, int rev, BaseType data, UUID holder)
        {
            this.section = section;
            this.status = status;
            this.rev = rev;
            this.data = data;
            this.holder = holder;
        }
    }

    private static class Section
    {
        public BaseType data;
        public int rev;
        public UUID claimant;
        public long claimed;

        public Section(BaseType data, int rev)
        {
            this.data = data;
            this.rev = rev;
        }
    }

    private static class Film
    {
        public final Map<String, Section> sections = new LinkedHashMap<>();
        public final Map<String, Integer> graves = new HashMap<>();
    }

    private final Store store;
    private final Map<String, Film> films = new HashMap<>();

    public FilmHub(Store store)
    {
        this.store = store;
    }

    private Film film(String id)
    {
        Film film = this.films.get(id);

        if (film == null)
        {
            MapType data = this.store.load(id);

            if (data == null)
            {
                return null;
            }

            film = new Film();

            for (Map.Entry<String, BaseType> entry : FilmSections.split(data).entrySet())
            {
                film.sections.put(entry.getKey(), new Section(entry.getValue(), 1));
            }

            this.films.put(id, film);
        }

        return film;
    }

    public synchronized Map<String, Integer> revisions(String id)
    {
        Map<String, Integer> revisions = new LinkedHashMap<>();
        Film film = this.film(id);

        if (film != null)
        {
            for (Map.Entry<String, Section> entry : film.sections.entrySet())
            {
                revisions.put(entry.getKey(), entry.getValue().rev);
            }
        }

        return revisions;
    }

    public synchronized MapType snapshot(String id)
    {
        Film film = this.film(id);

        return film == null ? null : this.merged(film);
    }

    public synchronized int replayIndex(String id, String replay)
    {
        Film film = this.film(id);

        if (film == null || !film.sections.containsKey(FilmSections.ORDER))
        {
            return -1;
        }

        Map<String, BaseType> data = new LinkedHashMap<>();

        for (Map.Entry<String, Section> entry : film.sections.entrySet())
        {
            data.put(entry.getKey(), entry.getValue().data);
        }

        return FilmSections.orderedIdList(data.get(FilmSections.ORDER), data).indexOf(replay);
    }

    public synchronized void forgetAll()
    {
        this.films.clear();
    }

    public synchronized void forget(String id)
    {
        this.films.remove(id);
    }

    public synchronized void rename(String from, String to)
    {
        Film film = this.films.remove(from);

        if (film != null)
        {
            this.films.put(to, film);
        }
    }

    public synchronized void release(String id, UUID player)
    {
        Film film = this.films.get(id);

        if (film != null)
        {
            for (Section section : film.sections.values())
            {
                if (player.equals(section.claimant))
                {
                    section.claimant = null;
                }
            }
        }
    }

    public synchronized void releasePlayer(UUID player)
    {
        for (Film film : this.films.values())
        {
            for (Section section : film.sections.values())
            {
                if (player.equals(section.claimant))
                {
                    section.claimant = null;
                }
            }
        }
    }

    public synchronized UUID claimant(String id, String section, long now)
    {
        Film film = this.films.get(id);
        Section value = film == null ? null : film.sections.get(section);

        return value == null || value.claimant == null || now - value.claimed > CLAIM_MILLIS ? null : value.claimant;
    }

    public synchronized List<Patch> diff(String id, MapType whole)
    {
        List<Patch> patches = new ArrayList<>();
        Film film = this.film(id);

        if (film == null)
        {
            return patches;
        }

        Map<String, BaseType> incoming = FilmSections.split(whole);

        for (Map.Entry<String, BaseType> entry : incoming.entrySet())
        {
            Section current = film.sections.get(entry.getKey());

            if (!FilmSections.isLocal(entry.getKey()) && (current == null || !BaseType.equals(current.data, entry.getValue())))
            {
                patches.add(new Patch(entry.getKey(), current == null ? 0 : current.rev, entry.getValue()));
            }
        }

        for (Map.Entry<String, Section> entry : film.sections.entrySet())
        {
            if (!incoming.containsKey(entry.getKey()) && !entry.getKey().equals(FilmSections.ORDER))
            {
                patches.add(new Patch(entry.getKey(), entry.getValue().rev, null));
            }
        }

        return patches;
    }

    public synchronized List<Result> apply(String id, UUID player, List<Patch> patches, long now, Guard guard)
    {
        List<Result> results = new ArrayList<>();
        Film film = this.film(id);

        if (film == null)
        {
            return results;
        }

        Patch order = null;
        java.util.Set<String> replays = this.replayIds(film);
        boolean changed = false;

        for (Patch patch : patches)
        {
            if (patch.section.equals(FilmSections.ORDER))
            {
                order = patch;

                continue;
            }

            Result result = this.applyOne(id, film, player, patch, now, guard);

            results.add(result);
            changed |= result.status == Status.OK;
        }

        if (order != null || !this.replayIds(film).equals(replays))
        {
            results.add(this.applyOrder(film, order));
            changed = true;
        }

        if (changed)
        {
            this.store.save(id, this.merged(film));
        }

        return results;
    }

    private Result applyOne(String id, Film film, UUID player, Patch patch, long now, Guard guard)
    {
        Section current = film.sections.get(patch.section);
        int rev = current == null ? film.graves.getOrDefault(patch.section, 0) : current.rev;

        UUID holder = guard == null ? null : guard.holder(id, patch.section);

        if (holder == null && current != null && current.claimant != null && now - current.claimed <= CLAIM_MILLIS)
        {
            holder = current.claimant;
        }

        if (holder != null && !holder.equals(player))
        {
            return new Result(patch.section, Status.LOCKED, rev, current == null ? null : current.data, holder);
        }

        if (patch.baseRev != rev)
        {
            if (current != null && patch.data != null && BaseType.equals(current.data, patch.data))
            {
                return new Result(patch.section, Status.OK, rev, current.data, null);
            }

            return new Result(patch.section, Status.CONFLICT, rev, current == null ? null : current.data, null);
        }

        if (patch.data == null)
        {
            if (current != null)
            {
                film.sections.remove(patch.section);
                film.graves.put(patch.section, rev + 1);
            }

            return new Result(patch.section, Status.OK, rev + 1, null, null);
        }

        if (current == null)
        {
            current = new Section(patch.data.copy(), rev + 1);

            film.sections.put(patch.section, current);
            film.graves.remove(patch.section);
        }
        else if (!BaseType.equals(current.data, patch.data))
        {
            current.data = patch.data.copy();
            current.rev += 1;
        }

        current.claimant = player;
        current.claimed = now;

        return new Result(patch.section, Status.OK, current.rev, current.data, null);
    }

    private java.util.Set<String> replayIds(Film film)
    {
        java.util.Set<String> ids = new java.util.HashSet<>();

        for (String section : film.sections.keySet())
        {
            if (FilmSections.isReplay(section))
            {
                ids.add(section);
            }
        }

        return ids;
    }

    private Result applyOrder(Film film, Patch patch)
    {
        Section current = film.sections.get(FilmSections.ORDER);
        Map<String, BaseType> data = new LinkedHashMap<>();

        for (Map.Entry<String, Section> entry : film.sections.entrySet())
        {
            data.put(entry.getKey(), entry.getValue().data);
        }

        ListType merged = new ListType();

        if (patch != null && patch.data != null)
        {
            data.put(FilmSections.ORDER, patch.data);
        }

        for (String replay : FilmSections.orderedIdList(data.get(FilmSections.ORDER), data))
        {
            merged.add(new StringType(replay));
        }

        if (current == null)
        {
            current = new Section(merged, 1);

            film.sections.put(FilmSections.ORDER, current);
        }
        else if (!BaseType.equals(current.data, merged))
        {
            current.data = merged;
            current.rev += 1;
        }

        return new Result(FilmSections.ORDER, Status.OK, current.rev, current.data, null);
    }

    private MapType merged(Film film)
    {
        Map<String, BaseType> data = new LinkedHashMap<>();

        for (Map.Entry<String, Section> entry : film.sections.entrySet())
        {
            data.put(entry.getKey(), entry.getValue().data);
        }

        return FilmSections.merge(data);
    }
}
