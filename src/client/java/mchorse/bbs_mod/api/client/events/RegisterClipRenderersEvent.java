package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.film.clips.renderer.IUIClipRenderer;
import mchorse.bbs_mod.ui.film.clips.renderer.UIClipRenderers;
import mchorse.bbs_mod.utils.clips.Clip;

public class RegisterClipRenderersEvent
{
    public void register(Class<? extends Clip> clazz, IUIClipRenderer renderer)
    {
        UIClipRenderers.register(clazz, renderer);
    }
}
