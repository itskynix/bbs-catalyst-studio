package mchorse.bbs_mod.ui.framework.elements.context;

import mchorse.bbs_mod.ui.framework.elements.windows.UITheme;
import mchorse.bbs_mod.ui.framework.elements.windows.GlassChrome;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.EventPropagation;
import org.lwjgl.glfw.GLFW;

public abstract class UIContextMenu extends UIElement
{
    public UIContextMenu()
    {
        super();

        this.eventPropagataion(EventPropagation.BLOCK_INSIDE);
    }

    public abstract boolean isEmpty();

    public void dismiss()
    {
        UIContext context = this.getContext();

        if (context == null || context.contextMenu == this)
        {
            this.removeFromParent();
        }
    }

    @Override
    public void removeFromParent()
    {
        UIContext context = this.getContext();

        super.removeFromParent();

        if (context != null)
        {
            context.dismissContextMenu(this);
        }
    }

    public abstract void setMouse(UIContext context);

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            this.removeFromParent();
        }

        return super.subMouseClicked(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.removeFromParent();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.renderBackground(context);

        super.render(context);

        UITheme.menuFrame(context.batcher, this.area, GlassChrome.RADIUS);
    }

    protected void renderBackground(UIContext context)
    {
        UITheme.menu(context, this.area, GlassChrome.RADIUS);
    }
}
