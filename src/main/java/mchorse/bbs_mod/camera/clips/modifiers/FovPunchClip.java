package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.camera.data.Position;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.clips.ClipContext;

public class FovPunchClip extends CameraClip
{
    public static final int DECAY_EXPONENTIAL = 0;
    public static final int DECAY_ELASTIC = 1;

    public static final int DECAYS = 2;

    public final ValueFloat intensity = new ValueFloat("punch_intensity", 0F, -30F, 30F);
    public final ValueFloat punchDuration = new ValueFloat("punch_duration", 8F, 1F, 200F);
    public final ValueInt decay = new ValueInt("punch_decay", DECAY_EXPONENTIAL, 0, DECAYS - 1);

    public FovPunchClip()
    {
        super();

        this.add(this.intensity);
        this.add(this.punchDuration);
        this.add(this.decay);
    }

    public static float shape(int decay, float progress)
    {
        if (progress <= 0F)
        {
            return 1F;
        }
        else if (progress >= 1F)
        {
            return 0F;
        }

        if (decay == DECAY_ELASTIC)
        {
            float left = 1F - progress;

            return left * left * (float) Math.cos(progress * 3F * Math.PI);
        }

        float k = 6F;
        float end = (float) Math.exp(-k);

        return ((float) Math.exp(-k * progress) - end) / (1F - end);
    }

    @Override
    protected void applyClip(ClipContext context, Position position)
    {
        float tick = context.relativeTick + context.transition;
        float length = Math.max(this.punchDuration.get(), 0.001F);
        float envelope = this.envelope.factorEnabled(this.duration.get(), tick);

        if (tick < 0F || tick >= length || envelope <= 0F)
        {
            return;
        }

        float punch = this.intensity.get() * envelope * shape(this.decay.get(), tick / length);

        position.angle.fov = Math.max(1F, Math.min(179F, position.angle.fov + punch));
    }

    @Override
    protected CameraClip create()
    {
        return new FovPunchClip();
    }
}
