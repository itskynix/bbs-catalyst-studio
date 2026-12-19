package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.SlantedShapes;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

public class ModelTitleBar extends UIElement
{
    private final Icon icon;
    private final IKey title;

    public ModelTitleBar(UIElement parent, Icon icon, IKey title, int height)
    {
        super();

        this.icon = icon;
        this.title = title;
        this.relative(parent).x(0).y(0).w(1F).h(height);
    }

    public static ModelTitleBar create(UIElement parent, Icon icon, IKey title, int height)
    {
        return new ModelTitleBar(parent, icon, title, height);
    }

    @Override
    public void render(UIContext context)
    {
        if (ClassicTheme.on())
        {
            ClassicTheme.header(context.batcher, this.area, this.area.h);
            context.batcher.icon(this.icon, Colors.WHITE, this.area.x + 2, this.area.y + (this.area.h - 16) / 2);
            context.batcher.text(this.title.get(), this.area.x + 22, this.area.y + (this.area.h - context.batcher.getFont().getHeight()) / 2 + 1, Colors.WHITE);
        }
        else
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
            SlantedShapes.header(context, this.area, this.icon, this.title.get(), this.area.h);
        }

        super.render(context);
    }
}
