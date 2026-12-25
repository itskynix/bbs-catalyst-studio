package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.utils.clips.Clip;

import java.util.List;
import java.util.function.DoubleUnaryOperator;

public class RainClip extends FxClip
{
    public static final int SOAK_STEP = 10;
    public static final float GROUND_SECONDS = 45F;
    public static final float ACTOR_SECONDS = 25F;

    private static final float DRY_RATIO = 3F;

    public static final String[] PRESETS = {"drizzle", "rain", "downpour", "storm"};
    public static final double[][] PRESET_VALUES = {
        {0.4D, 15D, 0.5D, 0D, 0.4D, 0.012D, 0.5D, 0.6D, 0.5D},
        {1D, 22D, 1.5D, 0D, 0.8D, 0.016D, 0.55D, 0.75D, 1D},
        {2D, 26D, 2.5D, 0D, 1.1D, 0.018D, 0.55D, 0.8D, 1.5D},
        {2.5D, 28D, 10D, 0D, 1.3D, 0.018D, 0.55D, 0.8D, 1.5D}
    };

    public final Channel amount = this.channel("rain_amount", 1D);
    public final Channel speed = this.channel("rain_speed", 22D);
    public final Channel wind = this.channel("rain_wind", 1.5D);
    public final Channel direction = this.channel("rain_direction", 0D);
    public final Channel length = this.channel("rain_length", 0.8D);
    public final Channel width = this.channel("rain_width", 0.016D);
    public final Channel brightness = this.channel("rain_brightness", 0.55D);
    public final Channel opacity = this.channel("rain_opacity", 0.75D);
    public final Channel splash = this.channel("rain_splash", 1D);

    public final Channel puddle = this.channel("rain_puddle", 1D);
    public final Channel reflection = this.channel("rain_reflection", 1D);
    public final Channel actors = this.channel("rain_actors", 1D);
    public final Channel soakSpeed = this.channel("rain_soak_speed", 1D);
    public final Channel soaked = this.channel("rain_soaked", 0D);

    public Channel[] presetChannels()
    {
        return new Channel[] {this.amount, this.speed, this.wind, this.direction, this.length, this.width, this.brightness, this.opacity, this.splash};
    }

    private static boolean isSteady(Channel... channels)
    {
        for (Channel channel : channels)
        {
            if (channel.channel.getKeyframes().size() > 1)
            {
                return false;
            }
        }

        return true;
    }

    private static double travel(DoubleUnaryOperator velocity, float tick, boolean steady)
    {
        if (steady || tick <= 0F)
        {
            return velocity.applyAsDouble(tick) * tick / 20D;
        }

        int whole = (int) tick;
        double sum = 0D;

        for (int i = 0; i < whole; i++)
        {
            sum += velocity.applyAsDouble(i + 0.5D);
        }

        float rest = tick - whole;

        return (sum + velocity.applyAsDouble(whole + rest * 0.5D) * rest) / 20D;
    }

    public float getSoaked()
    {
        return (float) Math.min(Math.max(this.soaked.get(0F), 0D), 1D);
    }

    public float soak(float wet, float tick, boolean open, float seconds)
    {
        float speed = (float) Math.max(this.soakSpeed.get(tick), 0D) * SOAK_STEP / 20F / seconds;
        float amount = open ? (float) Math.max(this.amount.get(tick), 0D) : 0F;
        float limit = Math.min(amount * 1.6F, 1F);

        if (wet < limit)
        {
            return Math.min(wet + speed * Math.max(amount, 0.2F), limit);
        }

        return Math.max(wet - speed / DRY_RATIO, limit);
    }

    private float groundWetness(float tick)
    {
        float wet = this.getSoaked();
        int steps = (int) Math.max(tick / SOAK_STEP, 0F);

        for (int i = 0; i < steps; i++)
        {
            wet = this.soak(wet, i * SOAK_STEP, true, GROUND_SECONDS);
        }

        float next = this.soak(wet, steps * SOAK_STEP, true, GROUND_SECONDS);

        return wet + (next - wet) * Math.min(Math.max(tick / SOAK_STEP - steps, 0F), 1F);
    }

    private double fall(double tick)
    {
        return Math.max(this.speed.get((float) tick), 1D);
    }

    private double windX(double tick)
    {
        return this.wind.get((float) tick) * Math.sin(Math.toRadians(this.direction.get((float) tick)));
    }

    private double windZ(double tick)
    {
        return this.wind.get((float) tick) * Math.cos(Math.toRadians(this.direction.get((float) tick)));
    }

    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {
        boolean breeze = isSteady(this.wind, this.direction);

        FxOverlay overlay = new FxOverlay(FxOverlay.RAIN)
            .set(0, Math.min(Math.max(this.amount.get(t), 0D), 4D) * factor)
            .set(1, travel(this::fall, t, isSteady(this.speed)))
            .set(2, travel(this::windX, t, breeze))
            .set(3, travel(this::windZ, t, breeze))
            .set(4, this.windX(t))
            .set(5, this.fall(t))
            .set(6, this.windZ(t))
            .set(7, Math.min(Math.max(this.length.get(t), 0.05D), 6D))
            .set(8, Math.min(Math.max(this.width.get(t), 0.002D), 0.2D))
            .set(9, Math.max(this.brightness.get(t), 0D))
            .set(10, Math.min(Math.max(this.opacity.get(t), 0D), 1D))
            .set(11, Math.min(Math.max(this.splash.get(t), 0D), 4D))
            .set(12, t / 20D)
            .set(13, this.groundWetness(t) * factor)
            .set(14, Math.min(Math.max(this.puddle.get(t), 0D), 2D))
            .set(15, Math.min(Math.max(this.reflection.get(t), 0D), 3D))
            .set(16, Math.min(Math.max(this.actors.get(t), 0D), 2D) * factor);

        overlay.source = this;
        overlay.tick = t;

        out.add(overlay);
    }

    @Override
    protected Clip create()
    {
        return new RainClip();
    }
}
