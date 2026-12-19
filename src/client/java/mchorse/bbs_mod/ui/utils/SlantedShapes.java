package mchorse.bbs_mod.ui.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;

public class SlantedShapes
{
    public static final int SLANT = 8;
    private static final int STRIP = 3;

    public static void header(UIContext context, Area area, Icon icon, String title, int height)
    {
        FontRenderer font = context.batcher.getFont();
        int ink = NostalgiaTheme.on() ? NostalgiaTheme.titleInk() : Colors.WHITE;
        int primary = BBSSettings.primaryColor.get();
        int textX = area.x + (icon == null ? 7 : 22);
        int width = Math.min(area.w - SLANT, textX - area.x + font.getWidth(title) + 8);

        if (ClassicTheme.on())
        {
            ClassicTheme.header(context.batcher, area, height);
        }
        else if (NostalgiaTheme.on())
        {
            NostalgiaTheme.header(context.batcher, area, height);
        }
        else if (MinecraftTheme.on())
        {
            MinecraftTheme.header(context.batcher, area, height);
        }
        else
        {
            for (int row = 0; row < height; row++)
            {
                int slant = Math.round(SLANT * (height - 1 - row) / (float) Math.max(1, height - 1));

                context.batcher.box(area.x, area.y + row, area.x + width + slant, area.y + row + 1, Colors.setA(primary, 0.22F));
            }

            context.batcher.box(area.x, area.y + height - 1, area.ex(), area.y + height, Colors.setA(primary, 0.8F));
        }

        if (icon != null)
        {
            context.batcher.icon(icon, ink, area.x + 3, area.y + (height - 16) / 2, 0F, 0F);
        }

        context.batcher.text(title, textX, area.y + (height - font.getHeight()) / 2 + 1, ink);
    }

    public static void watermark(UIContext context, Icon icon, int x, int y, int size, float alpha)
    {
        Texture texture = BBSModClient.getTextures().getTexture(icon.texture);
        float scale = icon.w / (float) size;

        for (int column = 0; column < size; column += STRIP)
        {
            int width = Math.min(STRIP, size - column);
            float fade = Math.min(1F, (size - column) / (size * 0.65F));

            context.batcher.texturedBox(texture, Colors.setA(Colors.WHITE, alpha * fade), x + column, y, width, size,
                icon.x + column * scale, icon.y, icon.x + (column + width) * scale, icon.y + icon.h,
                icon.textureW, icon.textureH);
        }
    }
}
