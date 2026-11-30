package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;

public class UIClipElement extends UIElement
{
    @Override
    public void render(UIContext context)
    {
        if (this.area.w <= 0 || this.area.h <= 0)
        {
            return;
        }

        context.batcher.clip(this.area, context);

        try
        {
            super.render(context);
        }
        finally
        {
            context.batcher.unclip(context);
        }
    }
}
