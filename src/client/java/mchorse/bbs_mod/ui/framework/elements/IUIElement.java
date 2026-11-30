package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;

public interface IUIElement
{
    public default void resize()
    {}

    public default boolean isEnabled()
    {
        return false;
    }

    public default boolean isVisible()
    {
        return true;
    }

    public default IUIElement mouseClicked(UIContext context)
    {
        return null;
    }

    public default IUIElement mouseScrolled(UIContext context)
    {
        return null;
    }

    public default IUIElement mouseReleased(UIContext context)
    {
        return null;
    }

    public default IUIElement keyPressed(UIContext context)
    {
        return null;
    }

    public default IUIElement textInput(UIContext context)
    {
        return null;
    }

    public default boolean canBeRendered(Area viewport)
    {
        return false;
    }

    public default void render(UIContext context)
    {}
}
