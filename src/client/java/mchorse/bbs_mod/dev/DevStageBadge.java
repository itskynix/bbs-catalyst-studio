package mchorse.bbs_mod.dev;

import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

public final class DevStageBadge
{
    private DevStageBadge()
    {}

    public static boolean visible()
    {
        return DevConfig.getStage() != DevStage.PUBLIC;
    }

    public static int color()
    {
        return switch (DevConfig.getStage())
        {
            case DEVELOPMENT, PRIVATE -> 0xffff5a4d;
            default -> 0xffffd23f;
        };
    }

    public static String name()
    {
        return DevConfig.getStage().name();
    }

    public static String screenLabel()
    {
        return "[Blockbuster Catalyst Studio - " + name() + " BUILD]";
    }

    public static String windowSuffix()
    {
        return visible() ? "- [Blockbuster Catalyst Studio " + name() + "]" : "";
    }

    public static void render(DrawContext context)
    {
        if (!visible())
        {
            return;
        }

        TextRenderer font = MinecraftClient.getInstance().textRenderer;
        String text = screenLabel();
        int w = font.getWidth(text) + 8;
        int x = (context.getScaledWindowWidth() - w) / 2;
        int color = color();

        context.fill(x, 2, x + w, 4 + font.fontHeight + 2, 0x60000000);
        context.fill(x, 2, x + w, 3, (color & 0xffffff) | 0xa0000000);
        context.drawText(font, text, x + 4, 5, (color & 0xffffff) | 0xb0000000, true);
    }

    public static void renderHubTag(Batcher2D batcher, int x, int y)
    {
        if (visible())
        {
            batcher.text("[" + name() + "]", x, y, color(), true);
        }
    }

    public static void refreshWindowTitle()
    {
        try
        {
            MinecraftClient.getInstance().updateWindowTitle();
        }
        catch (Throwable ignored)
        {}
    }
}
