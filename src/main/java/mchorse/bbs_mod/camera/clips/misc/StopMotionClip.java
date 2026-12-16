package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.Clips;

public class StopMotionClip extends KeyedToolClip
{
    public final ValueInt hold = new ValueInt("hold", 2, 1, 40);
    public final ValueBoolean camera = new ValueBoolean("camera", true);
    public final ValueBoolean actors = new ValueBoolean("actors", true);
    public final ValueBoolean world = new ValueBoolean("world", true);
    public final ValueFloat boil = new ValueFloat("boil", 0F, 0F, 1F);

    public StopMotionClip()
    {
        this.add(this.hold);
        this.add(this.camera);
        this.add(this.actors);
        this.add(this.world);
        this.add(this.boil);
    }

    public static float worldKey(Clips clips, float time)
    {
        if (clips == null)
        {
            return Float.NaN;
        }

        StopMotionClip found = null;

        for (Clip clip : clips.get())
        {
            if (!(clip instanceof StopMotionClip stop) || !stop.enabled.get() || !stop.world.get())
            {
                continue;
            }

            int start = clip.tick.get();

            if (time < start || time >= start + clip.duration.get())
            {
                continue;
            }

            if (found == null || clip.layer.get() >= found.layer.get())
            {
                found = stop;
            }
        }

        if (found == null)
        {
            return Float.NaN;
        }

        int start = found.tick.get();
        int hold = Math.max(1, found.hold.get());

        return start + (float) Math.floor((time - start) / hold) * hold;
    }

    public float[] boilOffset(int tick, String key)
    {
        float[] offset = new float[4];
        float amount = this.boil.get();

        if (amount <= 0F)
        {
            return offset;
        }

        int step = (int) Math.floor((tick - this.tick.get()) / (float) Math.max(1, this.hold.get()));
        int seed = key.hashCode() * 31 + step * 7919;

        offset[0] = noise(seed, 1) * 0.03F * amount;
        offset[1] = noise(seed, 2) * 0.01F * amount;
        offset[2] = noise(seed, 3) * 0.03F * amount;
        offset[3] = noise(seed, 4) * 3F * amount;

        return offset;
    }

    private static float noise(int seed, int channel)
    {
        int h = seed * 374761393 + channel * 668265263;

        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;

        return ((h & 0xFFFF) / 32767.5F) - 1F;
    }

    public static StopMotionClip find(Clips clips, float time, boolean forCamera)
    {
        if (clips == null)
        {
            return null;
        }

        StopMotionClip found = null;

        for (Clip clip : clips.get())
        {
            if (!(clip instanceof StopMotionClip stop) || !stop.enabled.get())
            {
                continue;
            }

            if (!(forCamera ? stop.camera.get() : stop.actors.get()))
            {
                continue;
            }

            int start = clip.tick.get();

            if (time < start || time >= start + clip.duration.get())
            {
                continue;
            }

            if (found == null || clip.layer.get() >= found.layer.get())
            {
                found = stop;
            }
        }

        return found;
    }

    public static float quantize(Clips clips, float time, boolean forCamera)
    {
        StopMotionClip stop = find(clips, time, forCamera);

        if (stop == null)
        {
            return time;
        }

        int start = stop.tick.get();
        int hold = Math.max(1, stop.hold.get());

        return start + (float) Math.floor((time - start) / hold) * hold;
    }

    public static boolean steps(Clips clips, int tick, boolean forCamera)
    {
        if (find(clips, tick, forCamera) == null || find(clips, tick - 1, forCamera) == null)
        {
            return false;
        }

        return quantize(clips, tick, forCamera) != quantize(clips, tick - 1, forCamera);
    }

    @Override
    protected Clip create()
    {
        return new StopMotionClip();
    }
}
