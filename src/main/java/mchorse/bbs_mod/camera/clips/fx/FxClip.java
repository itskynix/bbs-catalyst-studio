package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.clips.ClipContext;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

import java.util.ArrayList;
import java.util.List;

public abstract class FxClip extends CameraClip
{
    @Override
    public OverlapKind overlapKind()
    {
        return OverlapKind.EFFECT;
    }

    public static final String KEY = "fx";

    public static class Channel
    {
        public final String id;
        public final double fallback;
        public final KeyframeChannel<Double> channel;

        private Channel(String id, double fallback)
        {
            this.id = id;
            this.fallback = fallback;
            this.channel = new KeyframeChannel<>(id, KeyframeFactories.DOUBLE);
        }

        public double get(float tick)
        {
            return this.channel.isEmpty() ? this.fallback : this.channel.interpolate(tick);
        }
    }

    public final List<Channel> fxChannels = new ArrayList<>();

    public static List<FxOverlay> getOverlays(ClipContext context)
    {
        return context.clipData.get(KEY, ArrayList::new);
    }

    protected Channel channel(String id, double fallback)
    {
        Channel channel = new Channel(id, fallback);

        this.fxChannels.add(channel);
        this.add(channel.channel);

        return channel;
    }

    protected abstract void collect(float tick, float factor, List<FxOverlay> out);

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float tick = context.relativeTick + context.transition;
        float factor = this.envelope.factorEnabled(this.duration.get(), tick);

        if (context.clips != null)
        {
            factor *= this.overlapGain(context.clips.get(), this.tick.get() + tick);
        }

        if (factor <= 0F)
        {
            return;
        }

        this.collect(tick, factor, getOverlays(context));
    }

    @Override
    protected void breakDownClip(Clip original, int offset)
    {
        super.breakDownClip(original, offset);

        for (Channel channel : this.fxChannels)
        {
            channel.channel.moveX(-offset);
        }
    }
}
