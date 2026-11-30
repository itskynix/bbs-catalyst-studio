package mchorse.bbs_mod.film.pov;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class PovChatClip extends PovClip
{
    public final KeyframeChannel<String> chatText = this.channel("chat_text", KeyframeFactories.STRING);
    public final KeyframeChannel<Double> typed = this.channel("typed", KeyframeFactories.DOUBLE);
    public final KeyframeChannel<Boolean> background = this.channel("background_bar", KeyframeFactories.BOOLEAN);
    public final KeyframeChannel<Integer> cursor = this.channel("cursor_position", KeyframeFactories.INTEGER);
    public final KeyframeChannel<String> executed = this.channel("executed_text", KeyframeFactories.STRING);
    public final KeyframeChannel<Double> scroll = this.channel("chat_scroll", KeyframeFactories.DOUBLE);

    public final ValueBoolean suggestions = new ValueBoolean("command_suggestions", true);

    public PovChatClip()
    {
        super();

        this.add(this.suggestions);
    }

    @Override
    protected Clip create()
    {
        return new PovChatClip();
    }
}
