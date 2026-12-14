package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.List;

public class WorldBendClip extends FxClip
{
    public static final String[] PRESETS = {"corridor", "spiral", "fold", "planet", "turn", "endless", "breathing", "sea", "narrowing", "zigzag", "rift", "reset"};
    public static final double[][] PRESET_VALUES = {
        {180D, 0D, 0D, 0D, 0D, 16D, 1D, 0D, 30D, 30D, 0D, 0D},
        {720D, 0D, 0D, 0D, 0D, 16D, 1D, 0D, 4D, 80D, 0D, 0D},
        {0D, 180D, 0D, 0D, 0D, 16D, 1D, 0D, 16D, 48D, 0D, 0D},
        {0D, -40D, 0D, 0D, 0D, 16D, 1D, 0D, 8D, 160D, 0D, 0D},
        {0D, 0D, 90D, 0D, 0D, 16D, 1D, 0D, 10D, 40D, 0D, 0D},
        {0D, 0D, 0D, 3D, 0D, 16D, 1D, 0D, 6D, 20D, 0D, 0D},
        {0D, 0D, 0D, 0D, 0D, 24D, 0.5D, 0.15D, 2D, 10D, 0D, 0D},
        {0D, 0D, 0D, 0D, 1.5D, 20D, 1D, 0D, 6D, 20D, 0D, 0D},
        {0D, 0D, 0D, 0D, 0D, 16D, 1D, 0D, 3D, 40D, 0.8D, 0D},
        {0D, 0D, 0D, 0D, 0D, 24D, 0D, 0D, 4D, 12D, 0D, 4D},
        {0D, 0D, 0D, 1.5D, 0.6D, 14D, 1.5D, 0.06D, 5D, 45D, 0.3D, 0D},
        {0D, 0D, 0D, 0D, 0D, 16D, 1D, 0D, 4D, 40D, 0D, 0D}
    };
    public static final double[][] PRESET_END = {
        null, null, null, null, null, null, null, null, null, null,
        {540D, 160D, -35D, 2.5D, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, Double.NaN, 0.55D, Double.NaN},
        null
    };

    private static final float LIMIT = 30000000F;

    public final ValueBoolean anchored = new ValueBoolean("anchored", false);
    public final ValueFloat anchorX = new ValueFloat("anchor_x", 0F, -LIMIT, LIMIT);
    public final ValueFloat anchorY = new ValueFloat("anchor_y", 0F, -LIMIT, LIMIT);
    public final ValueFloat anchorZ = new ValueFloat("anchor_z", 0F, -LIMIT, LIMIT);
    public final ValueFloat direction = new ValueFloat("direction", 0F, -360F, 360F);

    public final Channel twist = this.channel("bend_twist", 180D);
    public final Channel bendUp = this.channel("bend_up", 0D);
    public final Channel bendSide = this.channel("bend_side", 0D);
    public final Channel stretch = this.channel("bend_stretch", 0D);
    public final Channel wave = this.channel("bend_wave", 0D);
    public final Channel waveLength = this.channel("bend_wave_length", 16D);
    public final Channel waveSpeed = this.channel("bend_wave_speed", 1D);
    public final Channel breathe = this.channel("bend_breathe", 0D);
    public final Channel start = this.channel("bend_start", 4D);
    public final Channel length = this.channel("bend_length", 40D);
    public final Channel height = this.channel("bend_height", 0D);
    public final Channel squeeze = this.channel("bend_squeeze", 0D);
    public final Channel zigzag = this.channel("bend_zigzag", 0D);

    public WorldBendClip()
    {
        super();

        this.add(this.anchored);
        this.add(this.anchorX);
        this.add(this.anchorY);
        this.add(this.anchorZ);
        this.add(this.direction);
    }

    public Channel[] presetChannels()
    {
        return new Channel[] {this.twist, this.bendUp, this.bendSide, this.stretch, this.wave, this.waveLength, this.waveSpeed, this.breathe, this.start, this.length, this.squeeze, this.zigzag};
    }

    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {
        out.add(new FxOverlay(FxOverlay.WORLD_BEND)
            .set(0, Math.toRadians(this.twist.get(t) * factor))
            .set(1, Math.toRadians(this.bendUp.get(t) * factor))
            .set(2, Math.toRadians(this.bendSide.get(t) * factor))
            .set(3, Math.max(this.stretch.get(t) * factor, -0.9D))
            .set(4, this.wave.get(t) * factor)
            .set(5, Math.max(this.waveLength.get(t), 0.5D))
            .set(6, this.waveSpeed.get(t))
            .set(7, this.breathe.get(t) * factor)
            .set(8, Math.max(this.start.get(t), 0D))
            .set(9, Math.max(this.length.get(t), 0.5D))
            .set(10, t / 20D)
            .set(11, this.anchored.get() ? 1D : 0D)
            .set(12, this.anchorX.get())
            .set(13, this.anchorY.get())
            .set(14, this.anchorZ.get())
            .set(15, Math.toRadians(this.direction.get()))
            .set(16, this.height.get(t))
            .set(17, Math.min(Math.max(this.squeeze.get(t) * factor, -2D), 0.95D))
            .set(18, this.zigzag.get(t) * factor));
    }

    @Override
    protected Clip create()
    {
        return new WorldBendClip();
    }
}
