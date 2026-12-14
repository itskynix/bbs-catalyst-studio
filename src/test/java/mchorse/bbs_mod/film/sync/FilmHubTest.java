package mchorse.bbs_mod.film.sync;

import mchorse.bbs_mod.camera.clips.misc.DialogueClip;
import mchorse.bbs_mod.film.dialogue.ScriptParser;
import mchorse.bbs_mod.film.dialogue.ScriptTimeline;
import mchorse.bbs_mod.settings.values.IValueListener;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.markers.SceneMarkers;
import org.joml.Vector3d;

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

    private static void sceneMarkers()
    {
        SceneMarkers marks = new SceneMarkers();
        SceneMarkers.Marker first = new SceneMarkers.Marker("");
        SceneMarkers.Marker second = new SceneMarkers.Marker("");
        first.title.set("Masa önü");
        first.color.set(0xffd170);
        first.place(new Vector3d(-15.25D, 64.5D, 0.125D));
        second.title.set(first.title.get());
        marks.add(first);
        marks.add(second);
        MapType data = film();
        data.put("markers", new ListType());
        data.put(marks.getId(), marks.toData());
        MapType merged = FilmSections.merge(FilmSections.split(data));
        SceneMarkers restored = new SceneMarkers();
        restored.fromData(merged.get(marks.getId()));
        SceneMarkers.Marker copy = (SceneMarkers.Marker) restored.get(first.getId());
        check(copy != null && copy.position().equals(first.position()), "fractional scene coordinates survive sync");
        check(copy.color.get().equals(first.color.get()) && copy.title.get().equals(first.title.get()), "scene mark style survives sync");
        check(restored.get(second.getId()) != copy && restored.getList().size() == 2, "duplicate names have independent IDs");
        check(merged.getList("markers").size() == 0, "time markers remain independent");
    }

    public static void main(String[] args)
    {
        sceneMarkers();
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

        dialogue();
        scripts();
        System.out.println("FilmHubTest OK");
    }

    private static void scripts()
    {
        List<ScriptParser.Entry> scenes = ScriptParser.parse("SAHNE 2: İÇ\n\nADA (ECE) — İÇ SES\n(Saate bakar, (sessizce)\nfısıldar)\n\nÇok mu geç?\nBilmiyorum.\n\nBir süre sessizlik.\n\nMERT (ALİ)\n[Güler]\nHayır.");
        List<DialogueClip> cues = ScriptTimeline.build(scenes, 60, 4, 120, 5, new HashMap<>());

        check(cues.size() == 2 && cues.get(0).line.get().equals("Çok mu geç? Bilmiyorum."), "screenplay blocks");
        check(cues.get(0).actor.get().equals("ECE") && cues.get(0).note.get().contains("İÇ SES") && cues.get(0).note.get().contains("fısıldar"), "actor and note");
        check(cues.get(0).tick.get() == 60 && cues.get(1).tick.get() == 65 + cues.get(0).duration.get(), "automatic spacing");
        List<ScriptParser.Entry> plain = ScriptParser.parse("**İpek:** (usulca) Merhaba.\nDeniz — Gel! [gülümser]\n\nİPEK: Geldim.");

        cues = ScriptTimeline.build(plain, 20, 2, 150, 2, new HashMap<>());
        check(cues.size() == 3 && cues.get(1).note.get().equals("gülümser") && cues.get(0).accent.get().equals(cues.get(2).accent.get()), "inline and markdown");
        check(ScriptParser.parse("Deniz | Dön.", "|").get(0).speaker.equals("Deniz"), "custom separator");
        plain.get(1).skipped = true;
        check(ScriptTimeline.build(plain, 20, 2, 150, 2, new HashMap<>()).size() == 2, "skip cue");
        String srt = "1\r\n00:00:01,500 --> 00:00:03,000\r\nEce: [Sakin] Bekle.\r\n\r\n2\r\n00:00:02,750 --> 00:00:05,000\r\nGeliyorum!";
        cues = ScriptTimeline.build(ScriptParser.parse(srt), 40, 3, 120, 3, new HashMap<>());
        check(cues.size() == 2 && cues.get(0).tick.get() == 70 && cues.get(0).duration.get() == 30, "srt timing");
        check(cues.get(1).layer.get() == 4 && cues.get(1).tick.get() == 95 && cues.get(1).line.get().equals("Geliyorum!"), "srt overlap");
        Clips clips = new Clips("camera", null);
        DialogueClip previous = new DialogueClip();

        clips.addClip(previous);
        int[] events = new int[2];
        clips.preCallback((value, flag) -> events[0]++);
        clips.postCallback((value, flag) ->
        {
            check(flag == IValueListener.FLAG_UNMERGEABLE, "batch undo flag");
            events[1]++;
        });
        clips.appendBatch(cues);
        check(events[0] == 1 && events[1] == 1 && clips.get(0) == previous && clips.calculateDuration() == 140, "one import edit");
    }

    private static void dialogue()
    {
        DialogueClip cue = new DialogueClip();

        cue.tick.set(120);
        cue.duration.set(40);
        cue.line.set("Son tren kaçta?");
        cue.speaker.set("Deniz");
        cue.note.set("Fısılda");
        DialogueClip next = (DialogueClip) cue.copy();

        next.tick.set(160);
        next.speaker.set("Ece");
        next.line.set("On ikide.");
        check(cue.speaker.get().equals("Deniz") && next.note.get().equals("Fısılda"), "dialogue copy");
        check(DialogueClip.at(List.of(cue), 19, false) == null, "dialogue preroll limit");
        check(DialogueClip.at(List.of(next, cue), 20, false).next() == cue, "dialogue preroll");
        DialogueClip.Cues playing = DialogueClip.at(List.of(next, cue), 120, true);

        check(playing.active().equals(List.of(cue)) && playing.next() == next, "dialogue recording tick");
        check(DialogueClip.at(List.of(next, cue), 160, true).active().equals(List.of(next)), "dialogue boundary");
        check(DialogueClip.at(List.of(next, cue), 200, true) == null, "dialogue end");
        next.tick.set(125);
        check(DialogueClip.at(List.of(next, cue), 127, true).active().equals(List.of(cue, next)), "dialogue overlap");
        cue.recording.set(false);
        next.enabled.set(false);
        check(DialogueClip.at(List.of(next, cue), 127, true) == null, "dialogue hidden");
        check(DialogueClip.at(List.of(next, cue), 127, false).active().equals(List.of(cue)), "dialogue editor");
        DialogueClip restored = new DialogueClip();

        restored.fromData(cue.toData());
        check(restored.line.get().equals(cue.line.get()) && !restored.recording.get() && restored.placement.get().windowY == 1F, "dialogue round trip");
    }
}
