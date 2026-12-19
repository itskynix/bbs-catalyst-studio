package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.GlassChrome;
import mchorse.bbs_mod.ui.framework.elements.windows.UIGlassButton;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIHubCreateButton extends UIClickable<UIHubCreateButton>
{
    private final IKey label;

    public UIHubCreateButton(IKey label, Consumer<UIHubCreateButton> callback)
    {
        super(callback);

        this.label = label;
    }

    @Override
    protected UIHubCreateButton get()
    {
        return this;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        if (ClassicTheme.on())
        {
            FontRenderer cfont = context.batcher.getFont();
            String ctext = cfont.limitToWidth(this.label.get(), this.area.w - 40);
            int ctotal = 16 + 4 + cfont.getWidth(ctext);
            int cx = this.area.mx() - ctotal / 2;

            ClassicTheme.button(context.batcher, this.area, true, this.hover);
            context.batcher.icon(Icons.ADD, Colors.WHITE, cx, this.area.my(), 0F, 0.5F);
            context.batcher.text(ctext, cx + 20, this.area.my(cfont.getHeight()), Colors.WHITE, true);

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.button(context.batcher, this.area, true, this.hover);

            FontRenderer nfont = context.batcher.getFont();
            String label = nfont.limitToWidth(this.label.get(), this.area.w - 12);

            context.batcher.text(label, this.area.mx() - nfont.getWidth(label) / 2, this.area.my(nfont.getHeight()), NostalgiaTheme.NEAR_WHITE, false);

            return;
        }

        int accent = BBSSettings.primaryColor.get() | Colors.A100;
        int color = this.hover ? Colors.mulRGB(accent, 1.15F) : accent;

        GlassChrome.shadow(context, this.area.x, this.area.y, this.area.ex(), this.area.ey(), 4, 0.3F);
        UIGlassButton.paintColoredGround(context, this.area, color);

        FontRenderer font = context.batcher.getFont();
        String text = font.limitToWidth(this.label.get(), this.area.w - 40);
        int iconSize = 16;
        int total = iconSize + 6 + font.getWidth(text);
        int x = this.area.mx() - total / 2;

        context.batcher.icon(Icons.ADD, Colors.WHITE, x, this.area.my(), 0F, 0.5F);
        context.batcher.text(text, x + iconSize + 6, this.area.my(font.getHeight()), Colors.WHITE, true);
    }
}
