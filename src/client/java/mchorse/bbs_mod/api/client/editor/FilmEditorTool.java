package mchorse.bbs_mod.api.client.editor;

import mchorse.bbs_mod.film.FilmTarget;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

public abstract class FilmEditorTool extends UIElement
{
    public FilmTarget target(FilmTarget original) { return null; }
    public Boolean startGizmo(UIContext context, int stencilIndex) { return null; }
    public boolean click(UIContext context) { return false; }
    public boolean release(UIContext context) { return false; }
    public boolean key(UIContext context) { return false; }
    public void updateTool(UIContext context) {}
    public void renderTool(WorldRenderContext context) {}
    public void stopTool() {}
}
