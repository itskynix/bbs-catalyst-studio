package mchorse.bbs_mod.film.sync;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FilmHubTest
{
    private static class MemoryStore implements FilmHub.Store
    {
        public final Map<String, MapType> films = new HashMap<>();
        public int saves;

        @Override
        public MapType load(String film)
        {
            MapType data = this.films.get(film);

            return data == null ? null : (MapType) data.copy();
        }

        @Override
        public boolean save(String film, MapType data)
        {
            this.films.put(film, (MapType) data.copy());
            this.saves += 1;

            return true;
        }
    }

    private static MapType replay(String id, String label)
    {
        MapType replay = new MapType();

        replay.putString("id", id);
        replay.putString("label", label);

        return replay;
    }

    private static MapType film(MapType... replays)
    {
        MapType film = new MapType();
        ListType list = new ListType();

        for (MapType replay : replays)
        {
            list.add(replay);
        }

        film.put("replays", list);
        film.put("camera", new ListType());
        film.putFloat("hp", 20F);

        return film;
    }

    private static List<String> labels(MapType film)
    {
        List<String> labels = new ArrayList<>();

        for (BaseType replay : film.getList("replays"))
        {
            labels.add(replay.asMap().getString("label"));
        }

        return labels;
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new IllegalStateException("FAILED: " + message);
        }
    }

    private static FilmHub.Patch patch(String section, int base, BaseType data)
    {
        return new FilmHub.Patch(section, base, data);
    }

    private static FilmHub.Status apply(FilmHub hub, UUID player, long now, FilmHub.Patch patch)
    {
        return hub.apply("f", player, List.of(patch), now, null).get(0).status;
    }

    public static void main(String[] args)
    {
        UUID anna = UUID.randomUUID();
        UUID bob = UUID.randomUUID();
        String a = "aaaaaaa1";
        String b = "bbbbbbb2";

        MemoryStore store = new MemoryStore();
        MapType original = film(replay(a, "Anna"), replay(b, "Bob"));

        store.films.put("f", original);

        check(BaseType.equals(FilmSections.merge(FilmSections.split(original)), original), "split and merge must round trip");

        FilmHub hub = new FilmHub(store);

        check(hub.revisions("f").get("replay:" + a) == 1, "sections start at revision one");

        long t = 1000L;

        check(apply(hub, anna, t, patch("replay:" + a, 1, replay(a, "Anna 2"))) == FilmHub.Status.OK, "a fresh patch applies");
        check(hub.revisions("f").get("replay:" + a) == 2, "an applied patch bumps the revision");
        check(labels(store.films.get("f")).get(0).equals("Anna 2"), "the film is persisted");

        check(apply(hub, bob, t + 1, patch("key:camera", 1, new ListType())) == FilmHub.Status.OK, "another section is free for another player");
        check(apply(hub, bob, t + 2, patch("replay:" + a, 2, replay(a, "Bob wrote this"))) == FilmHub.Status.LOCKED, "a claimed section is locked for others");
        check(apply(hub, anna, t + 3, patch("replay:" + a, 1, replay(a, "stale"))) == FilmHub.Status.CONFLICT, "a stale revision is a conflict");
        check(apply(hub, bob, t + FilmHub.CLAIM_MILLIS + 10, patch("replay:" + a, 2, replay(a, "Bob later"))) == FilmHub.Status.OK, "a claim expires");

        MapType camera = new MapType();
        ListType clips = new ListType();

        camera.putString("x", "y");
        clips.add(camera);

        FilmHub.Guard guard = (film, section) -> section.equals("replay:" + b) ? anna : null;

        check(hub.apply("f", bob, List.of(patch("replay:" + b, 1, replay(b, "Bob edit"))), t, guard).get(0).status == FilmHub.Status.LOCKED, "an outside holder locks a section");
        check(hub.apply("f", anna, List.of(patch("replay:" + b, 1, replay(b, "Anna edit"))), t, guard).get(0).status == FilmHub.Status.OK, "the holder can write");

        String c = "ccccccc3";
        String d = "ddddddd4";
        ListType orderOne = new ListType();
        ListType orderTwo = new ListType();

        for (String id : new String[] {a, b, c})
        {
            orderOne.add(new mchorse.bbs_mod.data.types.StringType(id));
        }

        for (String id : new String[] {a, b, d})
        {
            orderTwo.add(new mchorse.bbs_mod.data.types.StringType(id));
        }

        long later = t + 100_000L;

        hub.apply("f", anna, List.of(patch("replay:" + c, 0, replay(c, "Carl")), patch(FilmSections.ORDER, 1, orderOne)), later, null);
        hub.apply("f", bob, List.of(patch("replay:" + d, 0, replay(d, "Dina")), patch(FilmSections.ORDER, 1, orderTwo)), later, null);

        MapType merged = hub.snapshot("f");

        check(merged.getList("replays").size() == 4, "two simultaneous additions both survive, got " + labels(merged));

        List<FilmHub.Result> removed = hub.apply("f", anna, List.of(patch("replay:" + c, hub.revisions("f").get("replay:" + c), null)), later + 50_000L, null);

        check(removed.get(0).status == FilmHub.Status.OK, "a replay can be removed");
        check(hub.snapshot("f").getList("replays").size() == 3, "the removed replay leaves the film");

        MapType whole = hub.snapshot("f");

        whole.putFloat("hp", 5F);

        List<FilmHub.Patch> diff = hub.diff("f", whole);

        check(diff.size() == 1 && diff.get(0).section.equals("key:hp"), "a whole film save turns into only the changed sections");

        MapType legacy = film(replay("eeeeeee5", "No stable"));

        legacy.getList("replays").get(0).asMap().putString("id", "1");
        store.films.put("g", legacy);

        FilmHub other = new FilmHub(store);

        check(BaseType.equals(other.snapshot("g"), legacy), "a film without stable ids is kept whole");

        check(mchorse.bbs_mod.utils.PlayerColor.locatorBar(UUID.fromString("5668a2b6-edb2-48cf-90cb-f72d4e40f47f")) == 0x50E62A, "the locator bar color must match the game");

        System.out.println("FilmHubTest OK");
    }
}
