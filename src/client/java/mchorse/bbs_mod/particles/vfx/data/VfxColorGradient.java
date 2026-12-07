package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class VfxColorGradient
{
    public enum Mode
    {
        SOLID("solid"),
        GRADIENT("gradient"),
        RANDOM_CHOICE("random_choice");

        public final String id;

        Mode(String id)
        {
            this.id = id;
        }

        public static Mode fromId(String id)
        {
            if (id != null)
            {
                for (Mode m : values())
                {
                    if (m.id.equalsIgnoreCase(id))
                    {
                        return m;
                    }
                }
            }

            return GRADIENT;
        }
    }

    public static class Stop
    {
        public float t;
        public float r;
        public float g;
        public float b;
        public float a;

        public Stop(float t, float r, float g, float b, float a)
        {
            this.t = t;
            this.r = r;
            this.g = g;
            this.b = b;
            this.a = a;
        }

        public Stop copy()
        {
            return new Stop(this.t, this.r, this.g, this.b, this.a);
        }
    }

    public Mode mode = Mode.GRADIENT;
    public final List<Stop> stops = new ArrayList<>();

    public static VfxColorGradient solid(float r, float g, float b, float a)
    {
        VfxColorGradient grad = new VfxColorGradient();

        grad.mode = Mode.SOLID;
        grad.stops.add(new Stop(0F, r, g, b, a));

        return grad;
    }

    public static VfxColorGradient gradient(Stop... stops)
    {
        VfxColorGradient grad = new VfxColorGradient();

        grad.mode = Mode.GRADIENT;

        for (Stop s : stops)
        {
            grad.stops.add(s.copy());
        }

        grad.sortStops();

        return grad;
    }

    public static VfxColorGradient fire()
    {
        return gradient(
            new Stop(0.0F, 1.0F, 0.97F, 0.66F, 1.0F),
            new Stop(0.35F, 1.0F, 0.55F, 0.10F, 1.0F),
            new Stop(0.72F, 0.85F, 0.15F, 0.15F, 0.85F),
            new Stop(1.0F, 0.15F, 0.15F, 0.15F, 0.0F)
        );
    }

    public static VfxColorGradient smoke()
    {
        return gradient(
            new Stop(0.0F, 0.72F, 0.76F, 0.80F, 0.0F),
            new Stop(0.18F, 0.55F, 0.60F, 0.66F, 0.65F),
            new Stop(0.75F, 0.35F, 0.38F, 0.43F, 0.45F),
            new Stop(1.0F, 0.22F, 0.25F, 0.29F, 0.0F)
        );
    }

    public static VfxColorGradient magic()
    {
        return gradient(
            new Stop(0.0F, 0.45F, 0.95F, 1.0F, 1.0F),
            new Stop(0.45F, 0.66F, 0.33F, 0.97F, 0.95F),
            new Stop(1.0F, 0.20F, 0.10F, 0.50F, 0.0F)
        );
    }

    public static VfxColorGradient electric()
    {
        return gradient(
            new Stop(0.0F, 0.90F, 0.99F, 1.0F, 1.0F),
            new Stop(0.40F, 0.17F, 0.78F, 0.84F, 1.0F),
            new Stop(1.0F, 0.08F, 0.35F, 0.85F, 0.0F)
        );
    }

    public static VfxColorGradient rainbow()
    {
        return gradient(
            new Stop(0.00F, 1.0F, 0.2F, 0.2F, 1.0F),
            new Stop(0.25F, 1.0F, 0.85F, 0.2F, 1.0F),
            new Stop(0.50F, 0.2F, 0.95F, 0.45F, 1.0F),
            new Stop(0.75F, 0.2F, 0.75F, 1.0F, 1.0F),
            new Stop(1.00F, 0.85F, 0.3F, 1.0F, 0.0F)
        );
    }

    public void sortStops()
    {
        for (Stop s : this.stops)
        {
            s.t = Math.max(0F, Math.min(1F, s.t));
        }

        this.stops.sort(Comparator.comparingDouble((s) -> s.t));
    }

    public void sample(float t, float random01, float[] outRgba)
    {
        if (this.stops.isEmpty())
        {
            outRgba[0] = 1F;
            outRgba[1] = 1F;
            outRgba[2] = 1F;
            outRgba[3] = 1F;

            return;
        }

        int size = this.stops.size();

        if (this.mode == Mode.SOLID || size == 1)
        {
            Stop s = this.stops.get(0);

            outRgba[0] = s.r;
            outRgba[1] = s.g;
            outRgba[2] = s.b;
            outRgba[3] = s.a;

            return;
        }

        if (this.mode == Mode.RANDOM_CHOICE)
        {
            int idx = Math.min(size - 1, Math.max(0, (int) (random01 * size)));
            Stop s = this.stops.get(idx);

            outRgba[0] = s.r;
            outRgba[1] = s.g;
            outRgba[2] = s.b;
            outRgba[3] = s.a;

            return;
        }

        float ct = Math.max(0F, Math.min(1F, t));
        Stop first = this.stops.get(0);

        if (ct <= first.t)
        {
            outRgba[0] = first.r;
            outRgba[1] = first.g;
            outRgba[2] = first.b;
            outRgba[3] = first.a;

            return;
        }

        for (int i = 0; i < size - 1; i++)
        {
            Stop a = this.stops.get(i);
            Stop b = this.stops.get(i + 1);

            if (ct <= b.t)
            {
                float span = b.t - a.t;
                float u = span <= 1e-6F ? 1F : (ct - a.t) / span;

                outRgba[0] = a.r + (b.r - a.r) * u;
                outRgba[1] = a.g + (b.g - a.g) * u;
                outRgba[2] = a.b + (b.b - a.b) * u;
                outRgba[3] = a.a + (b.a - a.a) * u;

                return;
            }
        }

        Stop last = this.stops.get(size - 1);

        outRgba[0] = last.r;
        outRgba[1] = last.g;
        outRgba[2] = last.b;
        outRgba[3] = last.a;
    }

    public void sampleInto(float t, float random01, float[] rArr, float[] gArr, float[] bArr, float[] aArr, int idx)
    {
        if (this.stops.isEmpty())
        {
            rArr[idx] = 1F;
            gArr[idx] = 1F;
            bArr[idx] = 1F;
            aArr[idx] = 1F;

            return;
        }

        int size = this.stops.size();

        if (this.mode == Mode.SOLID || size == 1)
        {
            Stop s = this.stops.get(0);

            rArr[idx] = s.r;
            gArr[idx] = s.g;
            bArr[idx] = s.b;
            aArr[idx] = s.a;

            return;
        }

        if (this.mode == Mode.RANDOM_CHOICE)
        {
            int choice = Math.min(size - 1, Math.max(0, (int) (random01 * size)));
            Stop s = this.stops.get(choice);

            rArr[idx] = s.r;
            gArr[idx] = s.g;
            bArr[idx] = s.b;
            aArr[idx] = s.a;

            return;
        }

        float ct = Math.max(0F, Math.min(1F, t));
        Stop first = this.stops.get(0);

        if (ct <= first.t)
        {
            rArr[idx] = first.r;
            gArr[idx] = first.g;
            bArr[idx] = first.b;
            aArr[idx] = first.a;

            return;
        }

        for (int i = 0; i < size - 1; i++)
        {
            Stop a = this.stops.get(i);
            Stop b = this.stops.get(i + 1);

            if (ct <= b.t)
            {
                float span = b.t - a.t;
                float u = span <= 1e-6F ? 1F : (ct - a.t) / span;

                rArr[idx] = a.r + (b.r - a.r) * u;
                gArr[idx] = a.g + (b.g - a.g) * u;
                bArr[idx] = a.b + (b.b - a.b) * u;
                aArr[idx] = a.a + (b.a - a.a) * u;

                return;
            }
        }

        Stop last = this.stops.get(size - 1);

        rArr[idx] = last.r;
        gArr[idx] = last.g;
        bArr[idx] = last.b;
        aArr[idx] = last.a;
    }

    public VfxColorGradient copy()
    {
        VfxColorGradient copy = new VfxColorGradient();

        copy.mode = this.mode;

        for (Stop s : this.stops)
        {
            copy.stops.add(s.copy());
        }

        return copy;
    }

    public MapType toData()
    {
        MapType map = new MapType(false);

        map.putString("mode", this.mode.id);

        ListType list = new ListType();

        for (Stop s : this.stops)
        {
            MapType sm = new MapType(false);

            sm.putFloat("t", s.t);
            sm.putFloat("r", s.r);
            sm.putFloat("g", s.g);
            sm.putFloat("b", s.b);
            sm.putFloat("a", s.a);
            list.add(sm);
        }

        map.put("stops", list);

        return map;
    }

    public static VfxColorGradient fromData(MapType data, VfxColorGradient fallback)
    {
        if (data == null)
        {
            return fallback != null ? fallback.copy() : solid(1F, 1F, 1F, 1F);
        }

        VfxColorGradient grad = new VfxColorGradient();

        grad.mode = Mode.fromId(data.getString("mode", "gradient"));

        if (data.has("stops", BaseType.TYPE_LIST))
        {
            for (BaseType item : data.getList("stops"))
            {
                if (item.isMap())
                {
                    MapType sm = item.asMap();

                    grad.stops.add(new Stop(
                        sm.getFloat("t", 0F),
                        sm.getFloat("r", 1F),
                        sm.getFloat("g", 1F),
                        sm.getFloat("b", 1F),
                        sm.getFloat("a", 1F)
                    ));
                }
            }

            grad.sortStops();
        }
        else if (fallback != null)
        {
            for (Stop s : fallback.stops)
            {
                grad.stops.add(s.copy());
            }
        }

        return grad;
    }
}
