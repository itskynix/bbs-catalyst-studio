package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIClickable;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UILandingRow extends UIClickable<UILandingRow>
{
    public static final int HEIGHT = 20;

    private static final int ICON_X = 2;
    private static final int TEXT_X = 22;

    private final Icon icon;
    private final IKey label;

    private boolean accent;

    public UILandingRow(Icon icon, IKey label, Consumer<UILandingRow> callback)
    {
        super(callback);

        this.icon = icon;
        this.label = label;

        this.h(HEIGHT);
    }

    public UILandingRow accent()
    {
        this.accent = true;

        return this;
    }

    @Override
    protected UILandingRow get()
    {
        return this;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        Area area = this.area;
        FontRenderer font = context.batcher.getFont();
        boolean lit = this.hover && this.isEnabled();

        if (ClassicTheme.on())
        {
            String label = font.limitToWidth(this.label.get(), area.w - TEXT_X - 2);

            ClassicTheme.button(context.batcher, area, this.accent, lit);
            context.batcher.icon(this.icon, Colors.WHITE, area.x + ICON_X, area.my(), 0F, 0.5F);
            context.batcher.text(label, area.x + TEXT_X, area.y + (area.h - font.getHeight()) / 2 + 1, Colors.WHITE, false);

            return;
        }

        if (lit)
        {
            RowStyle.hover(context.batcher, area.x, area.y, area.w, area.h, 0);
        }

        if (this.accent)
        {
            RowStyle.swatch(context.batcher, area.x, area.y, area.h, BBSSettings.primaryColor.get() & Colors.RGB);
        }

        String text = font.limitToWidth(this.label.get(), area.w - TEXT_X - 2);

        context.batcher.icon(this.icon, RowStyle.iconColor(lit), area.x + ICON_X, area.my(), 0F, 0.5F);
        context.batcher.text(text, area.x + TEXT_X, area.y + (area.h - font.getHeight()) / 2 + 1, RowStyle.textColor(lit), false);
    }
}
