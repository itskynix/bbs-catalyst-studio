package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.dev.DevStageBadge;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.util.math.MatrixStack;

import java.util.List;

public class StudioSidebar extends UIElement
{
    public static final int SLANT = 24;

    private static final int MIN_W = 150;
    private static final int MAX_W = 220;
    private static final int PADDING = 14;
    private static final int MARK_SIZE = 200;
    private static final int STRIP = 2;
    private static final int SURFACE = 0xf2101722;

    private final Class<? extends UIDashboardPanel> panel;

    public StudioSidebar(Class<? extends UIDashboardPanel> panel)
    {
        this.panel = panel;
    }

    public static int widthFor(int screenWidth)
    {
        return Math.max(MIN_W, Math.min(MAX_W, screenWidth * 27 / 100));
    }

    @Override
    public void render(UIContext context)
    {
        FontRenderer font = context.batcher.getFont();
        int primary = Colors.A100 | BBSSettings.primaryColor.get();
        int textWidth = this.area.w - PADDING - SLANT - 8;
        int x = this.area.x + PADDING;

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.panel(context.batcher, this.area);
        }
        else         if (MinecraftTheme.on())
        {
            MinecraftTheme.plate(context.batcher, this.area);
        }

        for (int row = 0; !MinecraftTheme.on() && !NostalgiaTheme.on() && row < this.area.h; row += STRIP)
        {
            context.batcher.box(this.area.x, this.area.y + row, this.right(row), this.area.y + Math.min(this.area.h, row + STRIP), SURFACE);
        }

        this.renderWatermark(context, UICentralHubScreen.iconOf(this.panel));
        UICentralHubScreen.renderBadges(context, this.panel, x, this.area.y + 28, primary);

        String name = "§l" + UICentralHubScreen.nameOf(this.panel).get();
        float scale = Math.min(1.6F, textWidth / (float) font.getWidth(name));
        MatrixStack stack = context.batcher.getContext().getMatrices();

        stack.push();
        stack.translate(x, this.area.y + 46, 0F);
        stack.scale(scale, scale, 1F);
        context.batcher.text(name, 0, 0, Colors.WHITE, true);
        stack.pop();

        List<String> lines = font.wrap(UICentralHubScreen.descriptionOf(this.panel).get(), textWidth);

        for (int i = 0; i < Math.min(3, lines.size()); i++)
        {
            context.batcher.text(lines.get(i), x, this.area.y + 66 + i * (font.getHeight() + 2), Colors.setA(Colors.WHITE, 0.55F), false);
        }

        DevStageBadge.renderHubTag(context.batcher, x, this.area.y + 8);

        super.render(context);
    }

    private int right(int row)
    {
        if (NostalgiaTheme.on())
        {
            return this.area.ex();
        }

        if (MinecraftTheme.on())
        {
            return this.area.ex();
        }

        return this.area.ex() - Math.round(SLANT * row / (float) Math.max(1, this.area.h));
    }

    private void renderWatermark(UIContext context, Icon icon)
    {
        Texture texture = BBSModClient.getTextures().getTexture(icon.texture);
        int iconX = this.area.x - 48;
        int iconY = this.area.y - 36;
        float scale = icon.w / (float) MARK_SIZE;
        int end = Math.min(this.area.ey(), iconY + MARK_SIZE);

        for (int y = this.area.y; y < end; y += STRIP)
        {
            int from = this.area.x;
            int to = Math.min(this.right(y - this.area.y), iconX + MARK_SIZE);
            float alpha = 0.16F * Math.min(1F, (iconY + MARK_SIZE - y) / (MARK_SIZE * 0.6F));

            if (to > from && alpha > 0.01F)
            {
                context.batcher.texturedBox(texture, Colors.setA(Colors.WHITE, alpha), from, y, to - from, STRIP,
                    icon.x + (from - iconX) * scale, icon.y + (y - iconY) * scale,
                    icon.x + (to - iconX) * scale, icon.y + (y + STRIP - iconY) * scale,
                    icon.textureW, icon.textureH);
            }
        }
    }
}
