package mchorse.bbs_mod.videodance;

import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.camera.clips.CameraClipContext;
import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.overwrite.IdleClip;
import mchorse.bbs_mod.camera.clips.overwrite.KeyframeClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public class DanceWriter
{
    @SuppressWarnings("unchecked")
    public static void write(Replay replay, ModelForm form, int start, DanceMotion motion, boolean simplify)
    {
        int end = start + motion.length() - 1;
        boolean[] keep = motion.keyframes(simplify ? 6D : 0D, 0.03D);

        BaseValue.edit(replay.properties, (properties) ->
        {
            KeyframeChannel<Pose> pose = (KeyframeChannel<Pose>) properties.getOrCreate(form, "pose");
            Pose current = form.pose.get();
            Pose before = pose.isEmpty() ? current.copy() : pose.interpolate(start - 1).copy();
            Pose after = pose.isEmpty() ? current.copy() : pose.interpolate(end + 1).copy();
            List<MapType> keys = new ArrayList<>();

            keys.add(key(start - 1, before, "constant"));

            for (int i = 0; i < motion.length(); i++)
            {
                if (keep[i])
                {
                    keys.add(key(start + i, dancePose(before, motion, i), "linear"));
                }
            }

            keys.add(key(end + 1, after, "linear"));
            replace(pose, start - 1, end + 1, keys);

            for (Map.Entry<TrackId, KeyframeChannel> entry : new ArrayList<>(properties.tracks.entrySet()))
            {
                KeyframeChannel<?> channel = entry.getValue();

                if (channel.getFactory() != KeyframeFactories.POSE || !entry.getKey().toKey().startsWith("pose_overlay") || channel.isEmpty())
                {
                    continue;
                }

                KeyframeChannel<Pose> overlay = (KeyframeChannel<Pose>) channel;
                Pose first = overlay.interpolate(start - 1).copy();
                Pose last = overlay.interpolate(end + 1).copy();
                List<MapType> empty = new ArrayList<>();

                empty.add(key(start - 1, first, "constant"));
                empty.add(key(start, new Pose(), "constant"));
                empty.add(key(end + 1, last, "linear"));
                replace(overlay, start - 1, end + 1, empty);
            }
        });
    }

    public static void writeCamera(Clips clips, List<DanceCameraSolver.Shot> shots, int start, double yaw, String name)
    {
        DanceCameraSolver.Shot last = shots.get(shots.size() - 1);
        int end = start + last.start + last.positions.length;

        for (Clip clip : new ArrayList<>(clips.get()))
        {
            String title = clip.title.get();
            boolean ours = clip instanceof KeyframeClip && (title.startsWith("Koreograf ") || title.startsWith("Choreographer "));

            if (ours && clip.tick.get() < end && clip.tick.get() + clip.duration.get() > start)
            {
                clips.remove(clip);
            }
        }

        int layer = clips.get().isEmpty() ? 0 : clips.getTopLayer() + 1;

        for (int i = 0; i < shots.size(); i++)
        {
            DanceCameraSolver.Shot shot = shots.get(i);
            boolean[] keep = DanceCameraSolver.keyframes(shot.positions, 0.05D);
            KeyframeClip clip = new KeyframeClip();

            clip.title.set(name + " " + (i + 1));
            clip.layer.set(layer);
            clip.tick.set(start + shot.start);
            clip.duration.set(shot.positions.length);

            for (int j = 0; j < shot.positions.length; j++)
            {
                if (keep[j])
                {
                    clip.x.insert(j, shot.positions[j].x);
                    clip.y.insert(j, shot.positions[j].y);
                    clip.z.insert(j, shot.positions[j].z);
                }
            }

            clip.yaw.insert(0, yaw);
            clip.pitch.insert(0, 0D);
            clip.roll.insert(0, 0D);
            clip.fov.insert(0, DanceCameraSolver.FOV);
            clips.addClip(clip);
        }
    }

    public static void writeSound(Clips clips, Link sound, int start, int duration, String name)
    {
        for (Clip clip : new ArrayList<>(clips.get()))
        {
            if (clip instanceof AudioClientClip && clip.title.get().equals(name) && clip.tick.get() < start + duration && clip.tick.get() + clip.duration.get() > start)
            {
                clips.remove(clip);
            }
        }

        AudioClientClip clip = new AudioClientClip();

        clip.audio.set(sound);
        clip.title.set(name);
        clip.tick.set(start);
        clip.duration.set(duration);
        clip.layer.set(clips.get().isEmpty() ? 0 : clips.getTopLayer() + 1);
        clips.addClip(clip);
    }

    public static void extend(Clips clips, int end, Camera fallback, String name)
    {
        int duration = clips.calculateDuration();

        if (end <= duration || duration <= 0)
        {
            return;
        }

        IdleClip idle = new IdleClip();
        CameraClipContext context = new CameraClipContext();
        Position position = new Position();

        position.set(fallback);
        context.clips = clips;
        context.setup(duration - 1, 0F);

        for (Clip clip : clips.getClips(duration - 1))
        {
            context.apply(clip, position);
        }

        idle.position.get().copy(position);
        idle.title.set(name);
        idle.tick.set(duration);
        idle.duration.set(end - duration);
        idle.layer.set(0);
        clips.addClip(idle);
    }

    public static Pose dancePose(Pose base, DanceMotion motion, int index)
    {
        Pose pose = base.copy();

        for (int bone = 0; bone < DanceMotion.BONES.length; bone++)
        {
            PoseTransform transform = pose.getOrCreate(DanceMotion.BONES[bone]);

            transform.rotate.set(motion.rotations[index][bone]);
            transform.fix = 1F;

            if (bone == 0)
            {
                transform.translate.set(motion.anchor[index]);
            }
        }

        return pose;
    }

    private static MapType key(float tick, Pose pose, String interpolation)
    {
        MapType key = new MapType();

        key.putString("interp", interpolation);
        key.putFloat("tick", tick);
        key.put("value", KeyframeFactories.POSE.toData(pose));

        return key;
    }

    private static void replace(KeyframeChannel<Pose> channel, float from, float to, List<MapType> fresh)
    {
        MapType data = (MapType) channel.toData();
        List<MapType> all = new ArrayList<>(fresh);

        for (BaseType raw : data.getList("keyframes"))
        {
            float tick = raw.asMap().getFloat("tick");

            if (tick < from || tick > to)
            {
                all.add(raw.asMap());
            }
        }

        all.sort(Comparator.comparingDouble((map) -> map.getFloat("tick")));

        ListType list = new ListType();

        for (MapType map : all)
        {
            list.add(map);
        }

        data.put("keyframes", list);
        channel.fromData(data);
    }
}
