package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.utils.clips.Clip;

import java.util.List;

public class ScreenShaderGraphClip extends FxClip
{
    @Override
    protected void collect(float t, float factor, List<FxOverlay> out)
    {}

    @Override
    protected Clip create()
    {
        return new ScreenShaderGraphClip();
    }
}
