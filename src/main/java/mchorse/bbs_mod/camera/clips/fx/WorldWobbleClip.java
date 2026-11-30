package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.List;

public class WorldWobbleClip extends FxClip
{
    public static final int WAVE = 0;
    public static final int TWIRL = 1;

    private static final double TWIRL_GAIN = 25D;

    public final ValueInt mode = new ValueInt("mode", WAVE, WAVE, TWIRL);
    public final ValueFloat centerX = new ValueFloat("center_x", 0.5F, 0F, 1F);
    public final ValueFloat centerY = new ValueFloat("center_y", 0.5F, 0F, 1F);

    public final Channel frequency = this.channel("ripples", 4D);
    public final Channel amplitude = this.channel("amplitude", 0.02D);
    public final Channel speed = this.channel("speed", 1.2D);
    public final Channel depthCutoff = this.channel("depth_cutoff", 32D);

    public WorldWobbleClip()
    {
        super();

        this.add(this.mode);
        this.add(this.centerX);
        this.add(this.centerY);
    }

    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {
        out.add(new FxOverlay(FxOverlay.WORLD_WOBBLE)
            .set(0, this.frequency.get(t))
            .set(1, this.amplitude.get(t) * factor * (this.mode.get() == TWIRL ? TWIRL_GAIN : 1D))
            .set(2, this.speed.get(t))
            .set(3, Math.max(this.depthCutoff.get(t), 0.1D))
            .set(4, t / 20D)
            .set(8, this.mode.get())
            .set(9, this.centerX.get())
            .set(10, this.centerY.get()));
    }

    @Override
    protected Clip create()
    {
        return new WorldWobbleClip();
    }
}
