package mchorse.bbs_mod.camera.clips;

import mchorse.bbs_mod.camera.clips.misc.OverlayBox;
import mchorse.bbs_mod.settings.values.core.ValuePlacement;

public interface IPlaceableClip
{
    public ValuePlacement getPlacement();

    public OverlayBox getOverlayBox();
}
