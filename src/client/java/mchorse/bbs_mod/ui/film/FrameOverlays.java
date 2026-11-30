package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.camera.clips.misc.ImageClip;
import mchorse.bbs_mod.camera.clips.misc.SubtitleClip;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.utils.clips.ClipContext;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.List;

public class FrameOverlays
{
    private static final List<IFrameOverlayRenderer> RENDERERS = new ArrayList<>();

    public static void setup()
    {
        register(PostFxRenderer::render);
        register(DebrisSpawner::render);
        register(mchorse.bbs_mod.ui.recap.RecapHud::render);
        register(mchorse.bbs_mod.film.eye.PovHud::render);
        register((stack, batcher, context) -> UIImageRenderer.renderImages(stack, batcher, ImageClip.getImages(context)));
        register((stack, batcher, context) -> UISubtitleRenderer.renderSubtitles(stack, batcher, SubtitleClip.getSubtitles(context)));
    }

    public static void register(IFrameOverlayRenderer renderer)
    {
        RENDERERS.add(renderer);
    }

    public static void render(MatrixStack stack, Batcher2D batcher, ClipContext context)
    {
        for (IFrameOverlayRenderer renderer : RENDERERS)
        {
            renderer.render(stack, batcher, context);
        }
    }

    public static interface IFrameOverlayRenderer
    {
        public void render(MatrixStack stack, Batcher2D batcher, ClipContext context);
    }
}
