package mchorse.bbs_mod.camera.clips.misc;

import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.TimeWarping;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class SpeedClip extends KeyedToolClip implements TimeWarping
{
    @Override
    public OverlapKind overlapKind()
    {
        return OverlapKind.NONE;
    }

    public final ValueFloat speed = new ValueFloat("speed", 1F, 0F, 16F);
    public final ValueInt fade = new ValueInt("fade", 0, 0, 40);
    public final KeyframeChannel<Double> speedKeys = new KeyframeChannel<>("speed_keys", KeyframeFactories.DOUBLE);

    public SpeedClip()
    {
        this.add(this.speed);
        this.add(this.fade);
        this.add(this.speedKeys);
    }

    @Override
    public KeyframeChannel<Double> keys()
    {
        return this.speedKeys;
    }

    public float speedAt(float rel)
    {
        return (float) this.keyed(rel, this.speed.get(), 0D, 16D);
    }

    @Override
    public float warpRate(float relative)
    {
        return this.speedAt(relative);
    }

    @Override
    public int warpFade()
    {
        return this.fade.get();
    }

    @Override
    public boolean warpKeyed()
    {
        return !this.speedKeys.isEmpty();
    }

    @Override
    public long warpStamp()
    {
        long hash = Float.floatToRawIntBits(this.speed.get());

        hash = 31L * hash + this.fade.get();
        hash = 31L * hash + this.keysStamp();

        return hash;
    }

    @Override
    protected Clip create()
    {
        return new SpeedClip();
    }
}
