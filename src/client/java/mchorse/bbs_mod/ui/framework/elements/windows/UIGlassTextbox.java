package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.Area;

import java.util.function.Consumer;

public class UIGlassTextbox extends UITextbox
{
    private static final int RADIUS = 4;

    public UIGlassTextbox(Consumer<String> callback)
    {
        super(callback);

        this.background(false);
    }

    @Override
    public void render(UIContext context)
    {
        paintGround(context, this.area, this.isFocused());

        super.render(context);
    }

    public static void paintGround(UIContext context, Area a, boolean focused)
    {
        UITheme.textbox(context.batcher, a, RADIUS, focused);
    }
}
