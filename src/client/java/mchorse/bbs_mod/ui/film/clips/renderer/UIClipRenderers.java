package mchorse.bbs_mod.ui.film.clips.renderer;

import mchorse.bbs_mod.camera.clips.misc.AudioClientClip;
import mchorse.bbs_mod.camera.clips.misc.VideoClientClip;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.HashMap;
import java.util.Map;

public class UIClipRenderers
{
    private static final Map<Class, IUIClipRenderer> RENDERERS = new HashMap<>();

    private final UIClipRenderer defaultRenderer = new UIClipRenderer();

    public static void setup()
    {
        register(AudioClientClip.class, new UIAudioClipRenderer());
        register(VideoClientClip.class, new UIAudioClipRenderer());
    }

    public static void register(Class key, IUIClipRenderer renderer)
    {
        RENDERERS.put(key, renderer);
    }

    public <T extends Clip> IUIClipRenderer<T> get(T clip)
    {
        IUIClipRenderer renderer = RENDERERS.get(clip.getClass());

        return renderer == null ? this.defaultRenderer : renderer;
    }
}