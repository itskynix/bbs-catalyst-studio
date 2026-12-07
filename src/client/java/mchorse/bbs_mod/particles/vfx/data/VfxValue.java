package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class VfxValue
{
    public enum Mode
    {
        CONSTANT("constant"),
        RANGE("range"),
        CURVE("curve"),
        PARAM("param");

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

            return CONSTANT;
        }
    }

    public static class CurvePoint
    {
        public float t;
        public float value;

        public CurvePoint(float t, float value)
        {
            this.t = t;
            this.value = value;
        }

        public CurvePoint copy()
        {
            return new CurvePoint(this.t, this.value);
        }
    }

    public Mode mode = Mode.CONSTANT;
    public float constant = 1F;
    public float min = 0F;
    public float max = 1F;
    public final List<CurvePoint> curve = new ArrayList<>();
    public float curveScale = 1F;
    public VfxNamespace parameter = VfxNamespace.USER_1;
    public float paramScale = 1F;
    public float paramOffset = 0F;

    public static VfxValue constant(float value)
    {
        VfxValue v = new VfxValue();

        v.mode = Mode.CONSTANT;
        v.constant = value;
        v.min = value;
        v.max = value;
        v.curve.add(new CurvePoint(0F, 1F));
        v.curve.add(new CurvePoint(1F, 1F));

        return v;
    }

    public static VfxValue range(float min, float max)
    {
        VfxValue v = new VfxValue();

        v.mode = Mode.RANGE;
        v.constant = (min + max) * 0.5F;
        v.min = min;
        v.max = max;
        v.curve.add(new CurvePoint(0F, 1F));
        v.curve.add(new CurvePoint(1F, 1F));

        return v;
    }

    public static VfxValue curve(float... tvPairs)
    {
        VfxValue v = new VfxValue();

        v.mode = Mode.CURVE;

        for (int i = 0; i + 1 < tvPairs.length; i += 2)
        {
            v.curve.add(new CurvePoint(tvPairs[i], tvPairs[i + 1]));
        }

        v.sortCurve();

        return v;
    }

    public static VfxValue param(VfxNamespace namespace, float scale, float offset)
    {
        VfxValue v = new VfxValue();

        v.mode = Mode.PARAM;
        v.parameter = namespace == null ? VfxNamespace.USER_1 : namespace;
        v.paramScale = scale;
        v.paramOffset = offset;
        v.curve.add(new CurvePoint(0F, 1F));
        v.curve.add(new CurvePoint(1F, 1F));

        return v;
    }

    public static VfxValue presetLinearUp()
    {
        return curve(0F, 0F, 1F, 1F);
    }

    public static VfxValue presetLinearDown()
    {
        return curve(0F, 1F, 1F, 0F);
    }

    public static VfxValue presetBell()
    {
        return curve(0F, 0.15F, 0.28F, 1.0F, 0.72F, 0.85F, 1F, 0F);
    }

    public static VfxValue presetWave()
    {
        return curve(0F, 0.5F, 0.25F, 1F, 0.5F, 0.5F, 0.75F, 1F, 1F, 0F);
    }

    public static VfxValue presetFlat(float value)
    {
        return curve(0F, value, 1F, value);
    }

    public void sortCurve()
    {
        for (CurvePoint p : this.curve)
        {
            p.t = Math.max(0F, Math.min(1F, p.t));
        }

        this.curve.sort(Comparator.comparingDouble((p) -> p.t));
    }

    public float evaluateCurve(float t)
    {
        int size = this.curve.size();

        if (size == 0)
        {
            return 1F;
        }

        if (size == 1)
        {
            return this.curve.get(0).value;
        }

        float ct = Math.max(0F, Math.min(1F, t));
        CurvePoint first = this.curve.get(0);

        if (ct <= first.t)
        {
            return first.value;
        }

        for (int i = 0; i < size - 1; i++)
        {
            CurvePoint a = this.curve.get(i);
            CurvePoint b = this.curve.get(i + 1);

            if (ct <= b.t)
            {
                float span = b.t - a.t;

                if (span <= 1e-6F)
                {
                    return b.value;
                }

                float u = (ct - a.t) / span;
                float smooth = u * u * (3F - 2F * u);

                return a.value + (b.value - a.value) * smooth;
            }
        }

        return this.curve.get(size - 1).value;
    }

    public float evaluate(float normalizedT, float random01, float paramValue)
    {
        return switch (this.mode)
        {
            case CONSTANT -> this.constant;
            case RANGE -> this.min + (this.max - this.min) * random01;
            case CURVE -> this.evaluateCurve(normalizedT) * this.curveScale;
            case PARAM -> paramValue * this.paramScale + this.paramOffset;
        };
    }

    public VfxValue copy()
    {
        VfxValue copy = new VfxValue();

        copy.mode = this.mode;
        copy.constant = this.constant;
        copy.min = this.min;
        copy.max = this.max;
        copy.curveScale = this.curveScale;
        copy.parameter = this.parameter;
        copy.paramScale = this.paramScale;
        copy.paramOffset = this.paramOffset;

        for (CurvePoint p : this.curve)
        {
            copy.curve.add(p.copy());
        }

        return copy;
    }

    public MapType toData()
    {
        MapType map = new MapType(false);

        map.putString("mode", this.mode.id);
        map.putFloat("constant", this.constant);
        map.putFloat("min", this.min);
        map.putFloat("max", this.max);
        map.putFloat("curve_scale", this.curveScale);
        map.putString("param", this.parameter.getId());
        map.putFloat("param_scale", this.paramScale);
        map.putFloat("param_offset", this.paramOffset);

        ListType pts = new ListType();

        for (CurvePoint p : this.curve)
        {
            MapType pm = new MapType(false);

            pm.putFloat("t", p.t);
            pm.putFloat("v", p.value);
            pts.add(pm);
        }

        map.put("curve", pts);

        return map;
    }

    public static VfxValue fromData(BaseType data, VfxValue fallback)
    {
        if (data == null)
        {
            return fallback != null ? fallback.copy() : constant(1F);
        }

        if (BaseType.isNumeric(data))
        {
            return constant(data.asNumeric().floatValue());
        }

        if (!data.isMap())
        {
            return fallback != null ? fallback.copy() : constant(1F);
        }

        MapType map = data.asMap();
        VfxValue v = new VfxValue();

        v.mode = Mode.fromId(map.getString("mode", "constant"));
        v.constant = map.getFloat("constant", fallback != null ? fallback.constant : 1F);
        v.min = map.getFloat("min", fallback != null ? fallback.min : 0F);
        v.max = map.getFloat("max", fallback != null ? fallback.max : 1F);
        v.curveScale = map.getFloat("curve_scale", 1F);
        v.parameter = VfxNamespace.fromId(map.getString("param", VfxNamespace.USER_1.getId()));
        v.paramScale = map.getFloat("param_scale", 1F);
        v.paramOffset = map.getFloat("param_offset", 0F);

        if (map.has("curve", BaseType.TYPE_LIST))
        {
            ListType pts = map.getList("curve");

            for (BaseType item : pts)
            {
                if (item.isMap())
                {
                    MapType pm = item.asMap();

                    v.curve.add(new CurvePoint(pm.getFloat("t", 0F), pm.getFloat("v", 1F)));
                }
            }

            v.sortCurve();
        }
        else if (fallback != null)
        {
            for (CurvePoint p : fallback.curve)
            {
                v.curve.add(p.copy());
            }
        }

        return v;
    }
}
