package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.api.FormPropertyAliases;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.tracks.TrackBehaviour;
import mchorse.bbs_mod.film.replays.tracks.TrackBehaviours;
import mchorse.bbs_mod.film.replays.tracks.TrackContext;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.tracks.TrackKind;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.SlicePose;
import org.joml.Vector3f;
import mchorse.bbs_mod.utils.pose.Transform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public class FormProperties extends ValueGroup
{
    public static final String POSE_PROPERTY = "pose";

    private static final String TRACKS = "tracks";

    public final Map<TrackId, KeyframeChannel> tracks = new LinkedHashMap<>();

    private final List<MapType> foreignTracks = new ArrayList<>();

    public FormProperties(String id)
    {
        super(id);
    }

    public void shift(float tick)
    {
        for (KeyframeChannel<?> value : this.tracks.values())
        {
            for (Keyframe<?> keyframe : value.getKeyframes())
            {
                keyframe.setTick(keyframe.getTick() + tick);
            }
        }
    }

    public KeyframeChannel get(TrackId track)
    {
        return track == null ? null : this.tracks.get(track);
    }

    public boolean has(TrackId track)
    {
        return track != null && this.tracks.containsKey(track);
    }

    public KeyframeChannel getOrCreate(Form root, TrackId track)
    {
        if (track == null)
        {
            return null;
        }

        KeyframeChannel channel = this.tracks.get(track);

        if (channel != null)
        {
            return channel;
        }

        if (track.is(TrackKind.PROPERTY))
        {
            BaseValue property = FormUtils.getProperty(root, track.toKey());

            return property == null ? null : this.create(property);
        }

        return this.register(track, TrackBehaviours.factory(track));
    }

    public KeyframeChannel getOrCreate(TrackId track)
    {
        return this.getOrCreate(null, track);
    }

    public KeyframeChannel getOrCreate(Form root, String key)
    {
        return this.getOrCreate(root, TrackId.parse(key));
    }

    public KeyframeChannel create(BaseValue property)
    {
        if (property.isVisible() && property instanceof BaseKeyframeFactoryValue<?> keyframeFactoryValue)
        {
            TrackId track = TrackId.parse(FormUtils.getPropertyPath(property));

            if (track == null)
            {
                return null;
            }

            return this.register(track, keyframeFactoryValue.getFactory());
        }

        return null;
    }

    public KeyframeChannel register(TrackId track, IKeyframeFactory factory)
    {
        if (track == null || factory == null)
        {
            return null;
        }

        KeyframeChannel channel = this.tracks.get(track);

        if (channel == null)
        {
            channel = new KeyframeChannel(track.toKey(), factory);

            this.put(track, channel);
        }

        return channel;
    }

    public void put(TrackId track, KeyframeChannel channel)
    {
        if (track == null || channel == null)
        {
            return;
        }

        KeyframeChannel previous = this.tracks.put(track, channel);

        if (previous != null)
        {
            this.remove(previous);
        }

        this.add(channel);
    }

    public void remove(TrackId track)
    {
        KeyframeChannel channel = this.tracks.remove(track);

        if (channel != null)
        {
            this.remove(channel);
        }
    }

    public void applyProperties(Form form, float tick)
    {
        this.applyProperties(form, tick, 1F);
    }

    public void applyProperties(Form form, float tick, float blend)
    {
        this.apply(TrackContext.of(form), tick, blend);
    }

    public void apply(TrackContext context, float tick, float blend)
    {
        if (context.root() == null)
        {
            return;
        }

        float clampedBlend = MathUtils.clamp(blend, 0F, 1F);
        Map<TrackId, KeyframeChannel> boneTracks = new LinkedHashMap<>();

        for (Map.Entry<TrackId, KeyframeChannel> entry : this.tracks.entrySet())
        {
            if (entry.getKey().is(TrackKind.BONE))
            {
                boneTracks.put(entry.getKey(), entry.getValue());
            }
            else
            {
                apply(context, entry.getKey(), entry.getValue(), tick, clampedBlend);
            }
        }

        Set<String> processedForms = new HashSet<>();

        for (TrackId track : boneTracks.keySet())
        {
            String formPath = track.formPath();

            if (!processedForms.add(formPath))
            {
                continue;
            }

            if (!this.has(TrackId.property(formPath, POSE_PROPERTY)) && FormUtils.getForm(context.root(), formPath) instanceof IPosedForm posedForm)
            {
                posedForm.getPose().setRuntimeValue(null);
            }
        }

        for (Map.Entry<TrackId, KeyframeChannel> entry : boneTracks.entrySet())
        {
            apply(context, entry.getKey(), entry.getValue(), tick, clampedBlend);
        }
    }

    private static void apply(TrackContext context, TrackId track, KeyframeChannel channel, float tick, float blend)
    {
        TrackBehaviour behaviour = TrackBehaviours.of(track);

        if (behaviour != null)
        {
            behaviour.apply(context, track, channel, tick, blend);
        }
    }

    public void resetProperties(Form form)
    {
        if (form == null)
        {
            return;
        }

        for (TrackId track : this.tracks.keySet())
        {
            TrackBehaviour behaviour = TrackBehaviours.of(track);

            if (behaviour != null)
            {
                behaviour.reset(form, track);
            }
        }
    }

    public void migrateLegacySlice(Form root)
    {
        Set<String> legacyIds = Set.of(Form.LEGACY_SLICE_IDS);
        Map<String, Map<String, KeyframeChannel>> byForm = new LinkedHashMap<>();

        for (Map.Entry<TrackId, KeyframeChannel> entry : this.tracks.entrySet())
        {
            TrackId track = entry.getKey();

            if (track.is(TrackKind.PROPERTY) && legacyIds.contains(track.subject()))
            {
                byForm.computeIfAbsent(track.formPath(), (k) -> new LinkedHashMap<>()).put(track.subject(), entry.getValue());
            }
        }

        for (Map.Entry<String, Map<String, KeyframeChannel>> entry : byForm.entrySet())
        {
            String path = entry.getKey();
            Map<String, KeyframeChannel> legacy = entry.getValue();
            TrackId target = TrackId.property(path, Form.SLICE_POSE);

            for (String id : legacy.keySet())
            {
                this.remove(TrackId.property(path, id));
            }

            if (this.has(target))
            {
                continue;
            }

            Form form = root == null ? null : path.isEmpty() ? root : FormUtils.getForm(root, path);
            SlicePose base = form == null ? new SlicePose() : form.slicePose.get().copy();
            Map<Float, Keyframe<?>> ticks = new TreeMap<>();

            if (form == null)
            {
                base.enabled = true;
            }

            for (KeyframeChannel channel : legacy.values())
            {
                for (Object keyframe : channel.getKeyframes())
                {
                    ticks.putIfAbsent(((Keyframe<?>) keyframe).getTick(), (Keyframe<?>) keyframe);
                }
            }

            KeyframeChannel<SlicePose> channel = this.register(target, KeyframeFactories.SLICE_POSE);

            for (Map.Entry<Float, Keyframe<?>> tick : ticks.entrySet())
            {
                float t = tick.getKey();
                SlicePose pose = base.copy();
                Vector3f degrees = new Vector3f(base.getEulerRotation(new Vector3f())).mul((float) (180D / Math.PI));

                pose.setModeEuler();
                pose.translate.set(
                    sample(legacy.get("slice_pos_x"), t, pose.translate.x),
                    sample(legacy.get("slice_pos_y"), t, pose.translate.y),
                    sample(legacy.get("slice_pos_z"), t, pose.translate.z)
                );
                pose.rotate.set(
                    (float) Math.toRadians(sample(legacy.get("slice_pitch"), t, degrees.x)),
                    (float) Math.toRadians(sample(legacy.get("slice_yaw"), t, degrees.y)),
                    (float) Math.toRadians(sample(legacy.get("slice_roll"), t, degrees.z))
                );

                KeyframeChannel invert = legacy.get("slice_invert");

                if (invert != null && invert.interpolate(t, pose.invert) instanceof Boolean value)
                {
                    pose.invert = value;
                }

                int index = channel.insert(t, pose);
                Keyframe<SlicePose> created = channel.get(index);

                if (created != null)
                {
                    created.getInterpolation().fromData(tick.getValue().getInterpolation().toData());
                }
            }
        }
    }

    private static float sample(KeyframeChannel channel, float tick, float fallback)
    {
        if (channel == null || channel.isEmpty())
        {
            return fallback;
        }

        Object value = channel.interpolate(tick, null);

        return value instanceof Number number ? number.floatValue() : fallback;
    }

    public void cleanUp()
    {
        Iterator<Map.Entry<TrackId, KeyframeChannel>> it = this.tracks.entrySet().iterator();

        while (it.hasNext())
        {
            KeyframeChannel next = it.next().getValue();

            if (next.isEmpty())
            {
                it.remove();
                this.remove(next);
            }
        }
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (Map.Entry<TrackId, KeyframeChannel> entry : this.tracks.entrySet())
        {
            KeyframeChannel channel = entry.getValue();

            if (channel.isEmpty())
            {
                continue;
            }

            TrackId track = entry.getKey();
            MapType data = new MapType();

            data.putString("kind", track.kind().key);

            if (!track.formPath().isEmpty())
            {
                data.putString("form", track.formPath());
            }

            if (!track.subject().isEmpty())
            {
                data.putString("subject", track.subject());
            }

            if (!track.property().isEmpty())
            {
                data.putString("prop", track.property());
            }

            data.put("channel", channel.toData());
            list.add(data);
        }

        for (MapType foreign : this.foreignTracks)
        {
            list.add(foreign.copy());
        }

        MapType map = new MapType();

        map.put(TRACKS, list);

        return map;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.removeAll();
        this.tracks.clear();
        this.foreignTracks.clear();

        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        if (map.has(TRACKS) && map.get(TRACKS).isList())
        {
            this.readTracks(map.getList(TRACKS));
        }
        else
        {
            this.readLegacy(map);
        }
    }

    private void readTracks(ListType list)
    {
        for (int i = 0; i < list.size(); i++)
        {
            if (!list.get(i).isMap())
            {
                continue;
            }

            MapType data = list.get(i).asMap();
            TrackKind kind = TrackKind.byKey(data.getString("kind"));

            if (kind == null)
            {
                this.foreignTracks.add((MapType) data.copy());

                continue;
            }

            TrackId original = new TrackId(kind, data.getString("form"), data.getString("subject"), data.getString("prop"));
            TrackId track = FormPropertyAliases.resolve(original);
            if (!track.equals(original) && hasCanonicalTrack(list, track)) continue;
            KeyframeChannel channel = new KeyframeChannel(track.toKey(), null);

            channel.fromData(data.getMap("channel"));

            if (channel.getFactory() == null)
            {
                MapType foreign = (MapType) data.copy();
                if (!track.equals(original)) foreign.putString("subject", track.subject());
                this.foreignTracks.add(foreign);

                continue;
            }

            this.put(track, channel);
        }
    }

    private static boolean hasCanonicalTrack(ListType list, TrackId track)
    {
        for (int i = 0; i < list.size(); i++)
        {
            if (!list.get(i).isMap()) continue;
            MapType data = list.get(i).asMap();
            if (track.kind().key.equals(data.getString("kind")) && track.formPath().equals(data.getString("form"))
                && track.subject().equals(data.getString("subject")) && track.property().equals(data.getString("prop"))) return true;
        }
        return false;
    }

    private static MapType toForeignTrack(TrackId track, MapType channel)
    {
        MapType data = new MapType();

        data.putString("kind", track.kind().key);

        if (!track.formPath().isEmpty())
        {
            data.putString("form", track.formPath());
        }

        if (!track.subject().isEmpty())
        {
            data.putString("subject", track.subject());
        }

        if (!track.property().isEmpty())
        {
            data.putString("prop", track.property());
        }

        data.put("channel", channel.copy());

        return data;
    }

    private void readLegacy(MapType map)
    {
        for (String key : map.keys())
        {
            MapType mapType = map.getMap(key);

            if (mapType.isEmpty())
            {
                continue;
            }

            TrackId original = TrackId.parse(key);
            TrackId track = FormPropertyAliases.resolve(original);
            if (track != null && !track.equals(original) && map.has(track.toKey())) continue;

            if (track == null)
            {
                continue;
            }

            KeyframeChannel channel = new KeyframeChannel(track.toKey(), null);

            channel.fromData(mapType);

            if (key.endsWith("lighting") && channel.getFactory() == KeyframeFactories.BOOLEAN)
            {
                KeyframeChannel newChannel = new KeyframeChannel(track.toKey(), KeyframeFactories.FLOAT);

                for (Object keyframe : channel.getKeyframes())
                {
                    Keyframe kf = (Keyframe) keyframe;
                    Boolean v = (Boolean) kf.getValue();

                    newChannel.insert(kf.getTick(), v ? 1F : 0F);
                }

                channel = newChannel;
            }

            if (channel.getFactory() == KeyframeFactories.TRANSFORM && track.is(TrackKind.BONE))
            {
                KeyframeChannel newChannel = new KeyframeChannel(track.toKey(), KeyframeFactories.POSE_TRANSFORM);

                for (Object o : channel.getKeyframes())
                {
                    Keyframe kf = (Keyframe) o;
                    Object value = kf.getValue();
                    PoseTransform newValue = new PoseTransform();

                    if (value instanceof Transform)
                    {
                        newValue.copy((Transform) value);
                    }

                    Keyframe newKf = new Keyframe(kf.getId(), KeyframeFactories.POSE_TRANSFORM, kf.getTick(), newValue);

                    newKf.getInterpolation().copy(kf.getInterpolation());
                    newChannel.add(newKf);
                }

                newChannel.sort();

                channel = newChannel;
            }

            if (channel.getFactory() == null)
            {
                this.foreignTracks.add(toForeignTrack(track, mapType));

                continue;
            }

            this.put(track, channel);
        }
    }
}
