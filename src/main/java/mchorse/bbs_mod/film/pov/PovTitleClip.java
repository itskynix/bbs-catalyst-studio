package mchorse.bbs_mod.film.pov;

import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class PovTitleClip extends PovClip
{
    public final KeyframeChannel<String> titleText = this.channel("title_text", KeyframeFactories.STRING);
    public final KeyframeChannel<String> subtitleText = this.channel("subtitle_text", KeyframeFactories.STRING);
    public final KeyframeChannel<Double> titleOpacity = this.channel("title_opacity", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<String> actionBar = this.channel("action_bar", KeyframeFactories.STRING);
    public final KeyframeChannel<Double> actionOpacity = this.channel("action_opacity", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Boolean> actionRainbow = this.channel("action_rainbow", KeyframeFactories.BOOLEAN);

    @Override
    protected Clip create()
    {
        return new PovTitleClip();
    }
}
