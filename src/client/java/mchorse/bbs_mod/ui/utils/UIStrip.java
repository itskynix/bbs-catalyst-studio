package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

public class UIStrip extends UIElement
{
    private final int height;

    public UIStrip(int height)
    {
        this.height = height;

        this.row(0).height(height);
    }

    public int getHeight()
    {
        return this.height;
    }

    @Override
    public void add(IUIElement... elements)
    {
        for (IUIElement element : elements)
        {
            if (element instanceof UIElement uiElement)
            {
                uiElement.h(this.height);
            }
        }

        super.add(elements);
    }
}
