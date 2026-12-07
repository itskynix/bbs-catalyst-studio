package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public abstract class KeyedToolClip extends CameraClip
{
    @Override
    public OverlapKind overlapKind()
    {
        return OverlapKind.NONE;
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {}

    public KeyframeChannel<Double> keys()
    {
        return null;
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        KeyframeChannel<Double> keys = this.keys();

        if (keys != null)
        {
            keys.moveX(-offset);
        }
    }

    protected double keyed(float rel, double fallback, double min, double max)
    {
        KeyframeChannel<Double> keys = this.keys();
        double value = keys == null || keys.isEmpty() ? fallback : keys.interpolate(rel, fallback);

        return Math.max(min, Math.min(max, value));
    }

    public long keysStamp()
    {
        KeyframeChannel<Double> keys = this.keys();

        if (keys == null || keys.isEmpty())
        {
            return 0L;
        }

        long hash = 1125899906842597L;

        for (Keyframe<Double> key : keys.getKeyframes())
        {
            Double value = key.getValue();

            hash = 31L * hash + Float.floatToRawIntBits(key.getTick());
            hash = 31L * hash + Double.doubleToRawLongBits(value == null ? 0D : value);
            hash = 31L * hash + System.identityHashCode(key.getInterpolation().getInterp());
            hash = 31L * hash + Float.floatToRawIntBits(key.lx);
            hash = 31L * hash + Float.floatToRawIntBits(key.ly);
            hash = 31L * hash + Float.floatToRawIntBits(key.rx);
            hash = 31L * hash + Float.floatToRawIntBits(key.ry);
        }

        return hash == 0L ? 1L : hash;
    }
}
