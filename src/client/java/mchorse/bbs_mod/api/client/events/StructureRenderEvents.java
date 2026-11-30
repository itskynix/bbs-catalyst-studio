package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.forms.renderers.FormRenderingContext;
import mchorse.bbs_mod.forms.renderers.StructureFormRenderer;
import mchorse.bbs_mod.forms.structure.StructureRenderData;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;

public final class StructureRenderEvents
{
    public static final Event<Render> RENDER = EventFactory.createArrayBacked(Render.class,
        listeners -> (renderer, form, data, context) ->
        {
            for (Render listener : listeners) if (listener.render(renderer, form, data, context)) return true;
            return false;
        });
    public interface Render
    {
        boolean render(StructureFormRenderer renderer, StructureForm form, StructureRenderData data, FormRenderingContext context);
    }
    private StructureRenderEvents() {}
}
