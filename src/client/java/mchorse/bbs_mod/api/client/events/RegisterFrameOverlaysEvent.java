package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.film.FrameOverlays;

public class RegisterFrameOverlaysEvent
{
    public void register(FrameOverlays.IFrameOverlayRenderer renderer)
    {
        FrameOverlays.register(renderer);
    }
}
