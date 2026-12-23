package mchorse.bbs_mod.film.pov;

import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class PovScoreboardClip extends PovClip
{
    public static final char SCORE = '|';

    public final KeyframeChannel<String> boardTitle = this.channel("board_title", KeyframeFactories.STRING);
    public final KeyframeChannel<String> boardLines = this.channel("board_lines", KeyframeFactories.STRING);
    public final KeyframeChannel<Double> opacity = this.channel("opacity", KeyframeFactories.DOUBLE);

    @Override
    protected Clip create()
    {
        return new PovScoreboardClip();
    }
}
