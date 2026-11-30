package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.film.replays.UIReplayPropertiesPanel;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import java.util.function.BiFunction;
import java.util.function.Supplier;

public class RegisterReplayActionsEvent
{
    public void register(BiFunction<UIFilmPanel, Supplier<Replay>, UIElement> factory)
    {
        UIReplayPropertiesPanel.registerAction(factory);
    }
}
