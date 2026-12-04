package mchorse.bbs_mod.utils.clips;

import java.util.Arrays;
import java.util.List;

public final class TimeWarpMap
{
    public static final TimeWarpMap IDENTITY = new TimeWarpMap(new int[0], new double[0], new float[0], new float[0], 0L, false);

    private final int[] knots;
    private final double[] sourceAt;
    private final float[] startRate;
    private final float[] endRate;
    private final long stamp;
    private final boolean active;

    private TimeWarpMap(int[] knots, double[] sourceAt, float[] startRate, float[] endRate, long stamp, boolean active)
    {
        this.knots = knots;
        this.sourceAt = sourceAt;
        this.startRate = startRate;
        this.endRate = endRate;
        this.stamp = stamp;
        this.active = active;
    }

    public static long stampOf(Clips clips)
    {
        if (clips == null)
        {
            return 0L;
        }

        long hash = 1469598103934665603L;
        boolean any = false;

        for (Clip clip : clips.get())
        {
            if (!clip.enabled.get() || !(clip instanceof TimeWarping warp))
            {
                continue;
            }

            any = true;
            hash = mix(hash, warp.warpFreeze() ? 2L : 1L);
            hash = mix(hash, clip.tick.get());
            hash = mix(hash, clip.duration.get());
            hash = mix(hash, clip.layer.get());
            hash = mix(hash, warp.warpStamp());
        }

        return any ? (hash == 0L ? 1L : hash) : 0L;
    }

    private static long mix(long hash, long value)
    {
        hash ^= value;
        hash *= 1099511628211L;

        return hash ^ (hash >>> 32);
    }

    public boolean matches(long currentStamp)
    {
        return this.stamp == currentStamp;
    }

    public boolean isActive()
    {
        return this.active;
    }

    public static TimeWarpMap compile(Clips clips)
    {
        long stamp = stampOf(clips);

        if (stamp == 0L || clips == null)
        {
            return IDENTITY;
        }

        List<Clip> list = clips.get();
        int keyed = 0;

        for (Clip clip : list)
        {
            if (clip.enabled.get() && clip instanceof TimeWarping warp && !warp.warpFreeze() && warp.warpKeyed())
            {
                keyed += Math.max(0, clip.duration.get());
            }
        }

        int[] raw = new int[list.size() * 4 + 2 + keyed];
        int count = 0;

        raw[count++] = 0;

        for (Clip clip : list)
        {
            if (!clip.enabled.get() || !(clip instanceof TimeWarping warp))
            {
                continue;
            }

            int start = Math.max(0, clip.tick.get());
            int duration = Math.max(0, clip.duration.get());
            int end = start + duration;

            if (end <= start)
            {
                continue;
            }

            int ramp = Math.max(0, Math.min(warp.warpFade(), duration / 2));
            boolean curve = !warp.warpFreeze() && warp.warpKeyed();

            raw[count++] = start;
            raw[count++] = end;

            if (curve)
            {
                for (int t = start + 1; t < end; t++)
                {
                    raw[count++] = t;
                }
            }

            if (ramp > 0 && !curve)
            {
                raw[count++] = start + ramp;
                raw[count++] = end - ramp;
            }
        }

        if (count <= 1)
        {
            return new TimeWarpMap(new int[] {0}, new double[] {0D}, new float[] {1F}, new float[] {1F}, stamp, false);
        }

        Arrays.sort(raw, 0, count);

        int unique = 0;

        for (int i = 0; i < count; i++)
        {
            if (i == 0 || raw[i] != raw[i - 1])
            {
                raw[unique++] = raw[i];
            }
        }

        int[] knots = Arrays.copyOf(raw, unique);
        double[] sourceAt = new double[unique];
        float[] startRate = new float[unique];
        float[] endRate = new float[unique];
        double total = 0D;

        for (int i = 0; i < unique; i++)
        {
            sourceAt[i] = total;

            int a = knots[i];
            int b = i + 1 < unique ? knots[i + 1] : a + 1;

            if (b <= a)
            {
                startRate[i] = 1F;
                endRate[i] = 1F;

                continue;
            }

            float r0 = evalRate(list, a + 1e-4F);
            float r1 = i + 1 < unique ? evalRate(list, b - 1e-4F) : r0;

            startRate[i] = r0;
            endRate[i] = r1;

            if (i + 1 < unique)
            {
                total += integrateInterval(a, b, r0, r1);
            }
        }

        return new TimeWarpMap(knots, sourceAt, startRate, endRate, stamp, true);
    }

    private static double integrateInterval(int a, int b, float r0, float r1)
    {
        int span = b - a;

        if (Math.abs(r1 - r0) < 1e-6F)
        {
            return (double) span * r0;
        }

        return span * ((double) r0 + (double) r1) * 0.5D;
    }

    private static float evalRate(List<Clip> clips, float time)
    {
        float baseRate = 1F;
        int speedLayer = Integer.MIN_VALUE;
        float freezeFactor = 1F;

        for (int i = 0, n = clips.size(); i < n; i++)
        {
            Clip clip = clips.get(i);

            if (!clip.enabled.get() || !(clip instanceof TimeWarping warp))
            {
                continue;
            }

            int start = clip.tick.get();
            int duration = clip.duration.get();
            int end = start + duration;

            if (duration <= 0 || time < start || time >= end)
            {
                continue;
            }

            float weight = envelope(time, start, end, warp.warpFade());

            if (warp.warpFreeze())
            {
                freezeFactor = Math.min(freezeFactor, 1F - weight);
            }
            else if (clip.layer.get() >= speedLayer)
            {
                float target = warp.warpRate(time - start);

                speedLayer = clip.layer.get();
                baseRate = 1F + (target - 1F) * weight;
            }
        }

        return Math.max(0F, baseRate * freezeFactor);
    }

    private static float envelope(float time, int start, int end, int fadeTicks)
    {
        int ramp = Math.max(0, Math.min(fadeTicks, (end - start) / 2));

        if (ramp <= 0)
        {
            return 1F;
        }

        if (time < start + ramp)
        {
            float u = Math.max(0F, Math.min(1F, (time - start) / (float) ramp));

            return u * u * (3F - 2F * u);
        }

        if (time > end - ramp)
        {
            float u = Math.max(0F, Math.min(1F, (end - time) / (float) ramp));

            return u * u * (3F - 2F * u);
        }

        return 1F;
    }

    public float rateAt(float time)
    {
        if (!this.active || this.knots.length == 0 || time < 0F)
        {
            return 1F;
        }

        int idx = this.intervalOf(time);
        float r0 = this.startRate[idx];
        float r1 = this.endRate[idx];

        if (idx + 1 >= this.knots.length || Math.abs(r1 - r0) < 1e-6F)
        {
            return r0;
        }

        int a = this.knots[idx];
        int b = this.knots[idx + 1];
        float u = Math.max(0F, Math.min(1F, (time - a) / (float) (b - a)));

        return r0 + (r1 - r0) * (u * u * (3F - 2F * u));
    }

    public float sourceTime(float time)
    {
        if (!this.active || this.knots.length == 0)
        {
            return time;
        }

        if (time <= 0F)
        {
            return time;
        }

        int idx = this.intervalOf(time);
        int a = this.knots[idx];
        double base = this.sourceAt[idx];
        float r0 = this.startRate[idx];
        float r1 = this.endRate[idx];
        double dt = time - a;

        if (idx + 1 >= this.knots.length || Math.abs(r1 - r0) < 1e-6F)
        {
            return (float) (base + dt * r0);
        }

        int span = this.knots[idx + 1] - a;
        double u = Math.max(0D, Math.min(1D, dt / span));
        double integral = span * (r0 * u + (r1 - r0) * (u * u * u - 0.5D * u * u * u * u));

        return (float) (base + integral);
    }

    public float timelineTime(float scene)
    {
        if (!this.active || this.knots.length == 0 || scene <= 0F)
        {
            return scene;
        }

        float low = 0F;
        float high = Math.max(1F, scene);

        for (int i = 0; i < 64 && this.sourceTime(high) < scene; i++)
        {
            high *= 2F;
        }

        if (this.sourceTime(high) < scene)
        {
            return high;
        }

        for (int i = 0; i < 48; i++)
        {
            float mid = (low + high) * 0.5F;

            if (this.sourceTime(mid) < scene)
            {
                low = mid;
            }
            else
            {
                high = mid;
            }
        }

        return high;
    }

    private int intervalOf(float time)
    {
        int low = 0;
        int high = this.knots.length - 1;

        while (low < high)
        {
            int mid = (low + high + 1) >>> 1;

            if (this.knots[mid] <= time)
            {
                low = mid;
            }
            else
            {
                high = mid - 1;
            }
        }

        return low;
    }
}
