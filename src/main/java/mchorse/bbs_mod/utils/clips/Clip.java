package mchorse.bbs_mod.utils.clips;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.utils.MathUtils;

import java.util.List;

public abstract class Clip extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueString title = new ValueString("title", "");
    public final ValueInt layer = new ValueInt("layer", 0, 0, Integer.MAX_VALUE);
    public final ValueInt tick = new ValueInt("tick", 0, 0, Integer.MAX_VALUE);
    public final ValueInt duration = new ValueInt("duration", 1, 1, Integer.MAX_VALUE);
    public final Envelope envelope = new Envelope("envelope");
    public final ValueBoolean scripted = new ValueBoolean("scripted", false);
    public final ValueString link = new ValueString("link", "");

    public Clip()
    {
        super("");

        this.add(this.enabled);
        this.add(this.title);
        this.add(this.layer);
        this.add(this.tick);
        this.add(this.duration);
        this.add(this.envelope);
        this.scripted.invisible();
        this.add(this.scripted);
        this.link.invisible();
        this.add(this.link);
    }

    public boolean isGlobal()
    {
        return false;
    }

    public enum OverlapKind
    {
        NONE, AUDIO, CAMERA, EFFECT
    }

    public OverlapKind overlapKind()
    {
        return OverlapKind.NONE;
    }

    public static boolean canOverlap(Clip a, Clip b)
    {
        OverlapKind kind = a.overlapKind();

        return kind != OverlapKind.NONE && kind == b.overlapKind();
    }

    public float overlapGain(List<? extends Clip> clips, float tick)
    {
        OverlapKind kind = this.overlapKind();

        if (kind == OverlapKind.NONE || clips == null)
        {
            return 1F;
        }

        float gain = 1F;
        float a1 = this.tick.get();
        float a2 = a1 + this.duration.get();

        for (Clip other : clips)
        {
            if (other == this || other.overlapKind() != kind || !other.enabled.get() || other.layer.get() != this.layer.get())
            {
                continue;
            }

            float b1 = other.tick.get();
            float b2 = b1 + other.duration.get();
            float start = Math.max(a1, b1);
            float end = Math.min(a2, b2);

            if (end <= start)
            {
                continue;
            }

            float progress = MathUtils.clamp((tick - start) / (end - start), 0F, 1F);
            float smooth = progress * progress * (3F - 2F * progress);

            if (a1 > b1 && a2 > b2)
            {
                gain *= kind == OverlapKind.AUDIO ? (float) Math.sin(progress * Math.PI / 2D) : smooth;
            }
            else if (a1 < b1 && a2 < b2 && kind != OverlapKind.CAMERA)
            {
                gain *= kind == OverlapKind.AUDIO ? (float) Math.cos(progress * Math.PI / 2D) : 1F - smooth;
            }
        }

        return gain;
    }

    public boolean isInside(int tick)
    {
        int offset = this.tick.get();

        return tick >= offset && tick < offset + this.duration.get();
    }

    public void shift(double dx, double dy, double dz)
    {}

    public void shiftLeft(int tick)
    {}

    public void offsetKeyframes(int offset)
    {
        offsetKeyframesInGroup(this, offset);
    }

    private static void offsetKeyframesInGroup(mchorse.bbs_mod.settings.values.base.BaseValueGroup group, int offset)
    {
        for (mchorse.bbs_mod.settings.values.base.BaseValue value : group.getAll())
        {
            if (value instanceof mchorse.bbs_mod.utils.keyframes.KeyframeChannel<?> channel)
            {
                channel.moveX(offset);
            }
            else if (value instanceof mchorse.bbs_mod.settings.values.base.BaseValueGroup childGroup)
            {
                offsetKeyframesInGroup(childGroup, offset);
            }
        }
    }

    public Clip copy()
    {
        Clip clip = this.create();

        clip.copy(this);

        return clip;
    }

    protected abstract Clip create();

    public Clip breakDown(int offset)
    {
        int duration = this.duration.get();

        if (offset <= 0 || offset >= duration)
        {
            return null;
        }

        Clip clip = this.copy();

        clip.duration.set(duration - offset);
        clip.breakDownClip(this, offset);

        return clip;
    }

    protected void breakDownClip(Clip original, int offset)
    {
        this.envelope.breakDown(original, offset);
    }
}