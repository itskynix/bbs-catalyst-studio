package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIGlassButton extends UIButton
{
    private static final int RADIUS = 4;

    public static final int SECONDARY_FILL = 0xe61c2433;
    public static final int SECONDARY_HOVER = 0xf0263249;
    public static final int SECONDARY_FRAME = 0xff344258;

    private final boolean primary;

    public UIGlassButton(IKey label, boolean primary, Consumer<UIButton> callback)
    {
        super(label, callback);

        this.primary = primary;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        paint(this, context, this.primary, this.hover);
    }

    public static void paint(UIButton button, UIContext context, boolean primary, boolean hover)
    {
        Area a = button.area;
        int accent = Colors.A100 | BBSSettings.primaryColor.get();

        paintGround(context, a, primary, hover);

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(button.label.get(), a.w - 8);

        if (FrutigerAero.on())
        {
            int x = a.mx(font.getWidth(label));
            int y = a.my(font.getHeight());

            if (primary)
            {
                Batcher2D.keepWhite += 1;
                context.batcher.text(label, x, y, Colors.WHITE, false);
                Batcher2D.keepWhite -= 1;
            }
            else
            {
                context.batcher.text(label, x, y, Colors.A100 | FrutigerAero.INK, false);
            }
        }
        else
        {
            context.batcher.text(label, a.mx(font.getWidth(label)), a.my(font.getHeight()), UITheme.buttonText(primary, contrast(accent)), false);
        }

        button.renderLockedArea(context);
    }

    public static void paintColored(UIButton button, UIContext context, int fill)
    {
        Area a = button.area;

        paintColoredGround(context, a, fill);

        FontRenderer font = context.batcher.getFont();
        String label = font.limitToWidth(button.label.get(), a.w - 8);

        context.batcher.text(label, a.mx(font.getWidth(label)), a.my(font.getHeight()), button.textColor, button.textShadow);

        button.renderLockedArea(context);
    }

    public static void paintGround(UIContext context, Area a, boolean primary, boolean hover)
    {
        UITheme.button(context.batcher, a, RADIUS, primary, hover);
    }

    public static void paintColoredGround(UIContext context, Area a, int fill)
    {
        boolean opened = RoundedDraw.begin(context.batcher);

        RoundedDraw.fill(context.batcher, a.x, a.y, a.ex(), a.ey(), RADIUS, RoundedDraw.ALL, fill | Colors.A100);

        for (int k = 0; k < 4; k++)
        {
            RoundedDraw.band(context.batcher, a.x, a.y, a.ex(), a.ey(), RADIUS, RoundedDraw.ALL, a.y + k, a.y + k + 1, Colors.setA(Colors.WHITE, 0.16F * (1F - k / 4F)));
        }

        RoundedDraw.end(context.batcher, opened);
    }

    public static int contrast(int color)
    {
        int r = (color >> 16) & 0xff;
        int g = (color >> 8) & 0xff;
        int b = color & 0xff;

        return (0.299F * r + 0.587F * g + 0.114F * b) > 150F ? 0xff10141c : Colors.WHITE;
    }
}
