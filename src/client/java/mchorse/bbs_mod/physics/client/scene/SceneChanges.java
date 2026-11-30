package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeLoop;
import mchorse.bbs_mod.physics.engine.FilmPhysics;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class SceneChanges
{
    static final int NONE = Integer.MAX_VALUE;

    enum Poses
    {
        STAND,
        FROM,
        FORM,
        REPLAY,
        ALL
    }

    record Change(int tick, Replay replay, Poses poses)
    {
        static final Change NOTHING = new Change(NONE, null, Poses.STAND);
    }

    record Key(float tick, boolean enabled, BaseType data)
    {}

    private record Copy(List<Keyframe<?>> keyframes, List<Key> keys, List<KeyframeLoop> loops)
    {}

    private record Shot(int tick, BaseType data)
    {}

    private Map<KeyframeChannel<?>, Copy> channels = new IdentityHashMap<>();
    private Map<Clips, Map<Clip, Shot>> clips = new IdentityHashMap<>();

    private Map<Replay, MapType> forms = new IdentityHashMap<>();

    private boolean resync;

    void follow(Film film, Set<String> reach)
    {
        Map<KeyframeChannel<?>, Copy> knownChannels = this.channels;
        Map<Clips, Map<Clip, Shot>> knownClips = this.clips;
        Map<Replay, MapType> knownForms = this.forms;

        this.channels = new IdentityHashMap<>();
        this.clips = new IdentityHashMap<>();
        this.forms = new IdentityHashMap<>();

        if (this.resync)
        {
            knownChannels.clear();
            knownClips.clear();
            knownForms.clear();

            this.resync = false;
        }

        if (film == null)
        {
            return;
        }

        for (Replay replay : film.replays.getList())
        {
            Map<Clip, Shot> shots = knownClips.get(replay.actions);
            MapType form = knownForms.get(replay);

            this.clips.put(replay.actions, shots != null ? shots : shots(replay.actions));
            this.forms.put(replay, form != null ? form : formData(replay));

            if (reach.contains(replay.getId()))
            {
                for (KeyframeChannel<?> channel : channelsOf(replay))
                {
                    Copy copy = knownChannels.get(channel);

                    this.channels.put(channel, copy != null ? copy : copy(channel, null, null));
                }
            }
        }
    }

    Change affected(Film film, BaseValue value, Set<String> reach)
    {
        Replay owner = replayOf(value);

        if (owner != null && partOf(value, owner) == owner.form)
        {
            MapType now = formData(owner);
            MapType before = this.forms.put(owner, now);

            if (value == owner.form && now.equals(before))
            {
                return Change.NOTHING;
            }
        }

        Change change = classify(film, value);

        if (change.replay() == null || change.tick() == NONE)
        {
            if (change.poses() == Poses.ALL)
            {
                this.resync = true;
            }

            return change;
        }

        Replay replay = change.replay();
        BaseValue part = partOf(value, replay);

        if (part == null)
        {
            this.resync = true;

            return change;
        }

        if (part == replay.actions)
        {
            return new Change(this.clipsChanged(replay.actions), replay, Poses.STAND);
        }

        if (part != replay.keyframes && part != replay.properties)
        {
            return change;
        }

        if (!reach.contains(replay.getId()))
        {
            return Change.NOTHING;
        }

        for (BaseValue current = value; current != null && current != replay; current = current.getParent())
        {
            if (current instanceof KeyframeChannel<?> channel)
            {
                int tick = this.channelChanged(channel, value instanceof Keyframe<?> keyframe ? keyframe : null);

                return new Change(tick, replay, change.poses() == Poses.STAND ? Poses.STAND : Poses.FROM);
            }
        }

        for (KeyframeChannel<?> channel : channelsOf(replay))
        {
            this.channels.put(channel, copy(channel, null, null));
        }

        return new Change(0, replay, Poses.REPLAY);
    }

    static Change classify(Film film, BaseValue value)
    {
        if (value == film)
        {
            return new Change(0, null, Poses.ALL);
        }

        List<String> path = value.getPath().strings;

        if (!SceneEdits.matters(path))
        {
            return Change.NOTHING;
        }

        Replay replay = replayOf(value);

        if (replay == null)
        {
            return new Change(0, null, path.contains(FilmPhysics.KEY) ? Poses.STAND : Poses.ALL);
        }

        BaseValue part = partOf(value, replay);

        if (part == null)
        {
            return new Change(0, replay, Poses.REPLAY);
        }

        if (part == replay.actions)
        {
            return new Change(0, replay, Poses.STAND);
        }

        if (part == replay.keyframes || part == replay.properties)
        {
            String property = part == replay.properties ? SceneEdits.trackProperty(path) : null;

            return new Change(0, replay, property != null && ScenePoses.isPhysics(property) ? Poses.STAND : Poses.REPLAY);
        }

        if (part == replay.form)
        {
            if (value == replay.form)
            {
                return new Change(0, replay, Poses.FORM);
            }

            for (BaseValue current = value; current != null && current != replay.form; current = current.getParent())
            {
                if (ScenePoses.isPhysics(current.getId()))
                {
                    return new Change(0, replay, Poses.STAND);
                }
            }

            return new Change(0, replay, Poses.REPLAY);
        }

        return new Change(0, replay, ScenePoses.isPhysics(part.getId()) ? Poses.STAND : Poses.REPLAY);
    }

    void fingerprint(Film film, Set<String> reach, Fingerprint into)
    {
        into.put(FilmPhysics.of(film).toData());

        List<String> reached = new ArrayList<>(reach);

        reached.sort(null);
        into.put(reached.size());

        for (String id : reached)
        {
            into.put(id);
        }

        List<Replay> replays = film.replays.getList();

        into.put(replays.size());

        for (Replay replay : replays)
        {
            into.put(replay.getId());

            for (BaseValue value : replay.getAll())
            {
                if (value != replay.keyframes && value != replay.properties && value != replay.actions && value != replay.form)
                {
                    into.put(value.getId()).put(value.toData());
                }
            }

            MapType form = this.forms.get(replay);

            into.put(form != null ? form : formData(replay));

            Map<Clip, Shot> shots = this.clips.get(replay.actions);
            List<Clip> clips = replay.actions.get();

            into.put(clips.size());

            for (Clip clip : clips)
            {
                Shot shot = shots == null ? null : shots.get(clip);

                into.put(shot != null ? shot.tick() : clip.tick.get()).put(shot != null ? shot.data() : clip.toData());
            }

            if (!reach.contains(replay.getId()))
            {
                continue;
            }

            for (KeyframeChannel<?> channel : replay.keyframes.getChannels())
            {
                this.fingerprint(channel, into);
            }

            List<Object> tracks = new ArrayList<>(replay.properties.tracks.keySet());

            tracks.sort(Comparator.comparing(String::valueOf));

            for (Object track : tracks)
            {
                into.put(String.valueOf(track));
                this.fingerprint((KeyframeChannel<?>) replay.properties.tracks.get(track), into);
            }
        }
    }

    private void fingerprint(KeyframeChannel<?> channel, Fingerprint into)
    {
        Copy copy = this.channels.get(channel);

        if (copy == null)
        {
            copy = copy(channel, null, null);
        }

        into.put(channel.getId()).put(copy.keys().size());

        for (Key key : copy.keys())
        {
            into.put(key.tick()).put(key.enabled()).put(key.data());
        }

        into.put(copy.loops().size());

        for (KeyframeLoop loop : copy.loops())
        {
            into.put(loop.id()).put(loop.start()).put(loop.sourceEnd()).put(loop.end());
        }
    }

    private static Replay replayOf(BaseValue value)
    {
        for (BaseValue current = value; current != null; current = current.getParent())
        {
            if (current instanceof Replay replay)
            {
                return replay;
            }
        }

        return null;
    }

    private static MapType formData(Replay replay)
    {
        MapType data = FormUtils.toData(replay.form.get());

        return data == null ? new MapType() : data;
    }

    private static BaseValue partOf(BaseValue value, Replay replay)
    {
        BaseValue part = null;

        for (BaseValue current = value; current != null && current != replay; current = current.getParent())
        {
            part = current;
        }

        return part;
    }

    private int channelChanged(KeyframeChannel<?> channel, Keyframe<?> edited)
    {
        Copy before = this.channels.get(channel);
        Copy after = copy(channel, edited == null ? null : before, edited);

        this.channels.put(channel, after);

        if (before == null)
        {
            return 0;
        }

        return Math.min(firstChange(before.keys(), after.keys()), firstLoopChange(before.loops(), after.loops()));
    }

    static int firstChange(List<Key> before, List<Key> after)
    {
        int common = Math.min(before.size(), after.size());
        int first = 0;

        while (first < common && before.get(first).equals(after.get(first)))
        {
            first += 1;
        }

        if (first == before.size() && first == after.size())
        {
            return NONE;
        }

        int from = first;

        for (int counted = 0; counted < 2; )
        {
            from -= 1;

            if (from < 0)
            {
                return 0;
            }

            if (before.get(from).enabled())
            {
                counted += 1;
            }
        }

        float earliest = Float.POSITIVE_INFINITY;

        for (int i = from; i < before.size(); i++)
        {
            earliest = Math.min(earliest, before.get(i).tick());
        }

        for (int i = from; i < after.size(); i++)
        {
            earliest = Math.min(earliest, after.get(i).tick());
        }

        return Math.max(0, (int) Math.floor(earliest));
    }

    static int firstLoopChange(List<KeyframeLoop> before, List<KeyframeLoop> after)
    {
        if (before.equals(after))
        {
            return NONE;
        }

        float earliest = Float.POSITIVE_INFINITY;

        for (KeyframeLoop loop : before)
        {
            if (!after.contains(loop))
            {
                earliest = Math.min(earliest, loop.start());
            }
        }

        for (KeyframeLoop loop : after)
        {
            if (!before.contains(loop))
            {
                earliest = Math.min(earliest, loop.start());
            }
        }

        if (earliest == Float.POSITIVE_INFINITY)
        {
            for (KeyframeLoop loop : after)
            {
                earliest = Math.min(earliest, loop.start());
            }
        }

        return Float.isFinite(earliest) ? Math.max(0, (int) Math.floor(earliest)) : 0;
    }

    private int clipsChanged(Clips list)
    {
        Map<Clip, Shot> before = this.clips.get(list);
        Map<Clip, Shot> after = shots(list);

        this.clips.put(list, after);

        if (before == null)
        {
            return 0;
        }

        int first = NONE;

        for (Map.Entry<Clip, Shot> entry : after.entrySet())
        {
            Shot now = entry.getValue();
            Shot then = before.get(entry.getKey());

            if (then == null)
            {
                first = Math.min(first, now.tick());
            }
            else if (!then.equals(now))
            {
                first = Math.min(first, Math.min(then.tick(), now.tick()));
            }
        }

        for (Map.Entry<Clip, Shot> entry : before.entrySet())
        {
            if (!after.containsKey(entry.getKey()))
            {
                first = Math.min(first, entry.getValue().tick());
            }
        }

        return first == NONE ? NONE : Math.max(0, first);
    }

    private static List<KeyframeChannel<?>> channelsOf(Replay replay)
    {
        List<KeyframeChannel<?>> channels = new ArrayList<>(replay.keyframes.getChannels());

        for (KeyframeChannel<?> channel : replay.properties.tracks.values())
        {
            channels.add(channel);
        }

        return channels;
    }

    private static Copy copy(KeyframeChannel<?> channel, Copy known, Keyframe<?> edited)
    {
        Map<Keyframe<?>, Key> previous = null;

        if (known != null)
        {
            previous = new IdentityHashMap<>(known.keyframes().size());

            for (int i = 0; i < known.keyframes().size(); i++)
            {
                previous.put(known.keyframes().get(i), known.keys().get(i));
            }
        }

        List<Keyframe<?>> keyframes = new ArrayList<>(channel.getKeyframes());
        List<Key> keys = new ArrayList<>(keyframes.size());

        for (Keyframe<?> keyframe : keyframes)
        {
            Key key = previous == null || keyframe == edited ? null : previous.get(keyframe);

            keys.add(key != null ? key : new Key(keyframe.getTick(), true, keyframe.toData()));
        }

        return new Copy(keyframes, keys, List.copyOf(channel.getLoops()));
    }

    private static Map<Clip, Shot> shots(Clips list)
    {
        Map<Clip, Shot> shots = new IdentityHashMap<>();

        for (Clip clip : list.get())
        {
            shots.put(clip, new Shot(clip.tick.get(), clip.toData()));
        }

        return shots;
    }
}
