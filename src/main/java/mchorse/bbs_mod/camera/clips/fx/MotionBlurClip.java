package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.List;

public class MotionBlurClip extends FxClip
{
    public final ValueFloat shutter = new ValueFloat("shutter", 0.5F, 0F, 2F);
    public final ValueFloat rotationalMultiplier = new ValueFloat("rotational_multiplier", 1F, 0F, 5F);
    public final ValueFloat baseBlur = new ValueFloat("base_blur", 0F, 0F, 0.05F);
    public final ValueFloat whipPanMultiplier = new ValueFloat("whip_pan_multiplier", 1F, 1F, 5F);
    public final ValueFloat snapThreshold = new ValueFloat("snap_threshold", 180F, 10F, 2000F);

    public final Channel intensity = this.channel("intensity", 1D);

    public MotionBlurClip()
    {
        super();

        this.add(this.shutter);
        this.add(this.rotationalMultiplier);
        this.add(this.baseBlur);
        this.add(this.whipPanMultiplier);
        this.add(this.snapThreshold);
    }

    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {
        double scale = this.intensity.get(t) * factor;

        if (scale <= 0.001D)
        {
            return;
        }

        out.add(new FxOverlay(FxOverlay.MOTION_BLUR)
            .set(0, this.shutter.get() * scale)
            .set(1, this.rotationalMultiplier.get())
            .set(2, this.baseBlur.get() * scale)
            .set(6, this.whipPanMultiplier.get())
            .set(7, this.snapThreshold.get()));
    }

    @Override
    protected Clip create()
    {
        return new MotionBlurClip();
    }
}
