package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.forms.editors.utils.UIFormRenderer;
import mchorse.bbs_mod.ui.framework.UIContext;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public final class FormPreviewEvents
{
    public static final Event<Overlay> OVERLAY = EventFactory.createArrayBacked(Overlay.class,
        listeners -> (renderer, context) ->
        { for (Overlay listener : listeners) listener.render(renderer, context); });
    public interface Overlay { void render(UIFormRenderer renderer, UIContext context); }
    private FormPreviewEvents() {}
}
