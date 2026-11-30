package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.interps.Interpolation;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public class Keyframe <T> extends BaseValue
{
    private float tick;
    private T value;

    public float lx = 5;
    public float ly;
    public float rx = 5;
    public float ry;

    private Map<String, float[]> componentHandles;

    private final KeyframeStyle style = BBSSettings.getDefaultKeyframeStyle();

    private float duration;
    private float motionShift;
    private final Interpolation interp = new Interpolation("interp", Interpolations.MAP);

    private final IKeyframeFactory<T> factory;

    public Keyframe(String id, IKeyframeFactory<T> factory, float tick, T value)
    {
        this(id, factory);

        this.tick = tick;
        this.value = value;
    }

    public Keyframe(String id, IKeyframeFactory<T> factory)
    {
        super(id);

        this.factory = factory;

        if (factory != null && factory.isStepped())
        {
            this.interp.setInterp(Interpolations.CONST);
        }
    }

    public IKeyframeFactory<T> getFactory()
    {
        return this.factory;
    }

    public int contentHash()
    {
        int hash = Float.floatToIntBits(this.tick);

        hash = 31 * hash + Float.floatToIntBits(this.duration);
        hash = 31 * hash + Float.floatToIntBits(this.motionShift);
        hash = 31 * hash + Float.floatToIntBits(this.lx);
        hash = 31 * hash + Float.floatToIntBits(this.ly);
        hash = 31 * hash + Float.floatToIntBits(this.rx);
        hash = 31 * hash + Float.floatToIntBits(this.ry);
        hash = 31 * hash + this.componentHandlesHash();
        hash = 31 * hash + System.identityHashCode(this.interp.getInterp());
        hash = 31 * hash + Double.hashCode(this.interp.getV1());
        hash = 31 * hash + Double.hashCode(this.interp.getV2());
        hash = 31 * hash + Double.hashCode(this.interp.getV3());
        hash = 31 * hash + Double.hashCode(this.interp.getV4());
        hash = 31 * hash + (this.value == null || this.factory == null ? 0 : this.factory.contentHash(this.value));

        return hash;
    }

    private int componentHandlesHash()
    {
        int hash = 0;

        if (this.componentHandles != null)
        {
            for (Map.Entry<String, float[]> entry : this.componentHandles.entrySet())
            {
                hash += entry.getKey().hashCode() * 31 + Arrays.hashCode(entry.getValue());
            }
        }

        return hash;
    }

    public boolean hasComponentHandles()
    {
        return this.componentHandles != null && !this.componentHandles.isEmpty();
    }

    public float[] getComponentHandle(String key)
    {
        return this.componentHandles == null ? null : this.componentHandles.get(key);
    }

    public void putComponentHandle(String key, float lx, float ly, float rx, float ry)
    {
        if (this.componentHandles == null)
        {
            this.componentHandles = new LinkedHashMap<>();
        }

        this.componentHandles.put(key, new float[] {lx, ly, rx, ry});
    }

    public void setComponentHandle(String key, float lx, float ly, float rx, float ry)
    {
        this.preNotify();

        if (this.componentHandles == null)
        {
            this.componentHandles = new LinkedHashMap<>();
        }

        this.componentHandles.put(key, new float[] {lx, ly, rx, ry});
        this.postNotify();
    }

    public void clearComponentHandle(String key)
    {
        if (this.componentHandles == null || !this.componentHandles.containsKey(key))
        {
            return;
        }

        this.preNotify();
        this.componentHandles.remove(key);

        if (this.componentHandles.isEmpty())
        {
            this.componentHandles = null;
        }

        this.postNotify();
    }

    private void copyComponentHandles(Keyframe<?> from)
    {
        if (from.componentHandles == null)
        {
            this.componentHandles = null;

            return;
        }

        this.componentHandles = new LinkedHashMap<>();

        for (Map.Entry<String, float[]> entry : from.componentHandles.entrySet())
        {
            this.componentHandles.put(entry.getKey(), entry.getValue().clone());
        }
    }

    private static boolean sameComponentHandles(Keyframe<?> a, Keyframe<?> b)
    {
        boolean aEmpty = !a.hasComponentHandles();
        boolean bEmpty = !b.hasComponentHandles();

        if (aEmpty || bEmpty)
        {
            return aEmpty == bEmpty;
        }

        if (a.componentHandles.size() != b.componentHandles.size())
        {
            return false;
        }

        for (Map.Entry<String, float[]> entry : a.componentHandles.entrySet())
        {
            if (!Arrays.equals(entry.getValue(), b.componentHandles.get(entry.getKey())))
            {
                return false;
            }
        }

        return true;
    }

    public float getTick()
    {
        return this.tick;
    }

    public void setTick(float tick)
    {
        this.setTick(tick, false);
    }

    public void setTick(float tick, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.tick = tick;

        if (dirty) this.postNotify();
    }

    public float getDuration()
    {
        return this.duration;
    }

    public void setDuration(float duration)
    {
        this.preNotify();
        this.duration = Math.max(0, duration);
        this.postNotify();
    }

    public T getValue()
    {
        return this.value;
    }

    public float getMotionShift()
    {
        return this.motionShift;
    }

    public void setMotionShift(float shift)
    {
        this.setMotionShift(shift, true);
    }

    public void setMotionShift(float shift, boolean dirty)
    {
        float value = Float.isFinite(shift) ? Math.max(-0.49F, Math.min(0.49F, shift)) : 0F;
        if (value == this.motionShift) return;
        if (dirty) this.preNotify();
        this.motionShift = value;
        if (dirty) this.postNotify();
    }

    public boolean supportsMotionShift()
    {
        return (this.factory == null || !this.factory.isStepped()) && !this.interp.has(Interpolations.CONST);
    }

    public float remapMotion(float progress)
    {
        if (this.motionShift == 0F || progress <= 0F || progress >= 1F || !this.supportsMotionShift()) return progress;
        double midpoint = 0.5D + this.motionShift;
        return (float) (progress * (1D - midpoint) / (midpoint + (1D - 2D * midpoint) * progress));
    }

    public double getY()
    {
        return this.factory.getY(this.value);
    }

    public void setValue(T value)
    {
        this.setValue(value, false);
    }

    public void setValue(T value, boolean dirty)
    {
        if (dirty) this.preNotify();

        this.value = value;

        if (dirty) this.postNotify();
    }

    public Interpolation getInterpolation()
    {
        return this.interp;
    }

    public KeyframeStyle getStyle()
    {
        return this.style;
    }

    public void setStyle(KeyframeStyle style)
    {
        this.preNotify();
        this.style.copy(style);
        this.postNotify();
    }

    public void copy(Keyframe<T> keyframe)
    {
        this.tick = keyframe.tick;
        this.duration = keyframe.duration;
        this.motionShift = keyframe.motionShift;
        this.value = this.factory.copy(keyframe.value);
        this.interp.copy(keyframe.interp);
        this.style.copy(keyframe.style);

        this.lx = keyframe.lx;
        this.ly = keyframe.ly;
        this.rx = keyframe.rx;
        this.ry = keyframe.ry;
        this.copyComponentHandles(keyframe);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (super.equals(obj))
        {
            return true;
        }

        if (obj instanceof Keyframe<?> kf)
        {
            return this.tick == kf.tick
                && Objects.equals(this.value, kf.value)
                && this.lx == kf.lx
                && this.ly == kf.ly
                && this.rx == kf.rx
                && this.ry == kf.ry
                && sameComponentHandles(this, kf)
                && this.duration == kf.duration
                && this.motionShift == kf.motionShift
                && Objects.equals(this.interp, kf.interp);
        }

        return false;
    }

    @Override
    public BaseType toData()
    {
        MapType data = new MapType();

        data.putFloat("tick", this.tick);
        data.put("value", this.factory.toData(this.value));

        if (this.duration != 0F) data.putFloat("duration", this.duration);
        if (this.motionShift != 0F) data.putFloat("motion_shift", this.motionShift);
        if (this.interp.getInterp() != Interpolations.LINEAR) data.put("interp", this.interp.toData());
        if (this.lx != 5F) data.putFloat("lx", this.lx);
        if (this.ly != 0F) data.putFloat("ly", this.ly);
        if (this.rx != 5F) data.putFloat("rx", this.rx);
        if (this.ry != 0F) data.putFloat("ry", this.ry);

        if (this.hasComponentHandles())
        {
            MapType handles = new MapType();

            for (Map.Entry<String, float[]> entry : this.componentHandles.entrySet())
            {
                ListType list = new ListType();

                for (float value : entry.getValue())
                {
                    list.addFloat(value);
                }

                handles.put(entry.getKey(), list);
            }

            data.put("handles", handles);
        }

        this.style.toData(data);

        return data;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (!data.isMap())
        {
            return;
        }

        MapType map = data.asMap();

        this.setMotionShift(map.getFloat("motion_shift"), false);

        this.style.fromData(map);

        if (map.has("tick")) this.tick = map.getFloat("tick");
        if (map.has("duration")) this.duration = map.getFloat("duration");
        if (map.has("value")) this.value = this.factory.fromData(map.get("value"));
        if (map.has("interp")) this.interp.fromData(map.get("interp"));
        if (map.has("lx")) this.lx = map.getFloat("lx");
        if (map.has("ly")) this.ly = map.getFloat("ly");
        if (map.has("rx")) this.rx = map.getFloat("rx");
        if (map.has("ry")) this.ry = map.getFloat("ry");

        if (map.has("handles") && map.get("handles").isMap())
        {
            MapType handles = map.get("handles").asMap();

            this.componentHandles = null;

            for (String key : handles.keys())
            {
                BaseType entry = handles.get(key);

                if (entry != null && entry.isList() && entry.asList().size() >= 4)
                {
                    ListType list = entry.asList();

                    if (this.componentHandles == null)
                    {
                        this.componentHandles = new LinkedHashMap<>();
                    }

                    this.componentHandles.put(key, new float[] {list.getFloat(0), list.getFloat(1), list.getFloat(2), list.getFloat(3)});
                }
            }
        }
        else
        {
            this.componentHandles = null;
        }
    }

    public void copyOverExtra(Keyframe<?> a)
    {
        this.getInterpolation().copy(a.getInterpolation());
        this.setStyle(a.getStyle());
        this.setDuration(a.getDuration());
        this.setMotionShift(a.getMotionShift());

        this.lx = a.lx;
        this.ly = a.ly;
        this.rx = a.rx;
        this.ry = a.ry;
        this.copyComponentHandles(a);
    }
}
