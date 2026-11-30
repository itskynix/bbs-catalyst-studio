package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.film.UIFilmPreview;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

import java.util.function.Function;

public class RegisterPreviewOverlaysEvent
{
    public void register(Function<UIFilmPreview, UIElement> factory)
    {
        UIFilmPreview.registerOverlay(factory);
    }
}
