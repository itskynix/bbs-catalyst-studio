package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIModeTab extends UIButton
{
    private static final int SLANT = 8;

    private final Icon icon;
    public boolean slantLeft;

    public UIModeTab(Icon icon, IKey label, Consumer<UIButton> callback)
    {
        super(label, callback);

        this.icon = icon;
    }

    @Override
    protected void renderSkin(UIContext context)
    {
        if (ClassicTheme.on())
        {
            boolean on = this.isEnabled();
            FontRenderer classicFont = context.batcher.getFont();
            int fg = on ? Colors.WHITE : 0xFF666666;
            String shown = classicFont.limitToWidth(this.label.get(), this.area.w - 24);

            ClassicTheme.tab(context.batcher, this.area, this.primaryStyle, this.hover && on);
            context.batcher.icon(this.icon, fg, this.area.x + 2, this.area.y + (this.area.h - 16) / 2);
            context.batcher.text(shown, this.area.x + 22, this.area.y + (this.area.h - classicFont.getHeight()) / 2 + 1, fg);

            return;
        }

        if (MinecraftTheme.on())
        {
            super.renderSkin(context);

            return;
        }

        int primary = BBSSettings.primaryColor.get();
        boolean enabled = this.isEnabled();
        int h = this.area.h;
        float fill = this.primaryStyle ? 0.30F : (this.hover && enabled ? 0.14F : 0.06F);

        for (int row = 0; row < h; row++)
        {
            int slant = Math.round(SLANT * (h - 1 - row) / (float) Math.max(1, h - 1));

            context.batcher.box(this.area.x + (this.slantLeft ? slant : 0), this.area.y + row, this.area.ex() - SLANT + slant, this.area.y + row + 1, Colors.setA(this.primaryStyle ? primary : Colors.WHITE, fill));
        }

        FontRenderer font = context.batcher.getFont();
        String text = font.limitToWidth(this.label.get(), this.area.w - 34);
        int color = enabled ? (this.primaryStyle ? Colors.WHITE : 0xFFB4C4D4) : 0xFF556677;
        int total = 16 + 4 + font.getWidth(text);
        int x = this.area.x + (this.slantLeft ? SLANT / 2 : 0) + Math.max(4, (this.area.w - SLANT - total) / 2);

        context.batcher.icon(this.icon, color, x, this.area.y + (h - 16) / 2, 0F, 0F);
        context.batcher.text(text, x + 20, this.area.y + (h - font.getHeight()) / 2 + 1, color);
    }
}
