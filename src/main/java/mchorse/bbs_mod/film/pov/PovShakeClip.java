package mchorse.bbs_mod.film.pov;

import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class PovShakeClip extends PovClip
{
    public final KeyframeChannel<Double> hurtTime = this.channel("hurt_time", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> maxHurtTime = this.channel("max_hurt_time", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> damageTiltYaw = this.channel("damage_tilt_yaw", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> deathTime = this.channel("death_time", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> intensity = this.channel("intensity", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> shakeAmplitude = this.channel("shake_amplitude", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Double> shakeFrequency = this.channel("shake_frequency", KeyframeFactories.DOUBLE);

    @Override
    protected Clip create()
    {
        return new PovShakeClip();
    }
}
