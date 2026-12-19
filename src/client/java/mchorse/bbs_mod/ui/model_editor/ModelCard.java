package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.utils.colors.Colors;

public class ModelCard extends UIElement
{
    private final IKey caption;
    private final int accent;

    public ModelCard(IKey caption, int accent, UIElement... children)
    {
        super();

        this.caption = caption;
        this.accent = accent;

        this.column(4).vertical().stretch().padding(6);

        UIElement spacer = new UIElement();

        spacer.h(10);
        this.add(spacer);
        this.add(children);
    }

    @Override
    public void render(UIContext context)
    {
        int x = this.area.x;
        int y = this.area.y;

        if (ClassicTheme.on())
        {
            context.batcher.box(x, y, this.area.ex(), y + 16, 0x0fffffff);
            context.batcher.box(x, y, x + 3, y + 16, this.accent);
            context.batcher.text(this.caption.get(), x + 8, y + 4, Colors.WHITE);
        }
        else
        {
            context.batcher.box(x, y, this.area.ex(), this.area.ey(), 0x30000000);
            context.batcher.box(x, y, x + 2, this.area.ey(), this.accent);
            context.batcher.text(this.caption.get().toUpperCase(java.util.Locale.ROOT), x + 8, y + 4, Colors.setA(this.accent, 1F), false);
        }

        super.render(context);
    }
}
