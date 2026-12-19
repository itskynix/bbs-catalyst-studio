package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.utils.colors.Colors;

public class RowStyle
{
    public static final int STRIPE = 2;

    private static final float HEADER_NEAR = 0.2F;
    private static final float HEADER_FAR = 0.04F;

    private static final float HOVER_NEAR = 0.22F;
    private static final float HOVER_FAR = 0.03F;

    private static final float PICK_NEAR = 0.5F;
    private static final float PICK_HOVER_NEAR = 0.62F;
    private static final float PICK_FAR = 0.08F;

    private static final float CARRIED_NEAR = 0.3F;
    private static final float CARRIED_FAR = 0.05F;

    private static final float DROP_NEAR = 0.35F;
    private static final float DROP_FAR = 0.05F;

    private static final int SWATCH = 24;
    private static final float SWATCH_NEAR = 0.25F;

    private static final float REST_TEXT = 0.85F;

    public static int textColor(boolean lit)
    {
        if (NostalgiaTheme.on())
        {
            return lit ? NostalgiaTheme.NEAR_WHITE : Colors.setA(Colors.WHITE, REST_TEXT);
        }

        return lit ? Colors.WHITE : Colors.setA(Colors.WHITE, REST_TEXT);
    }

    public static int textColor(boolean lit, int color)
    {
        return lit ? Colors.A100 | color : Colors.mulA(Colors.A100 | color, REST_TEXT);
    }

    public static int iconColor(boolean lit)
    {
        return textColor(lit);
    }

    public static void row(Batcher2D batcher, int x, int y, int w, int h, int color, boolean header, boolean hover, boolean picked)
    {
        if (ClassicTheme.on())
        {
            ClassicTheme.row(batcher, x, y, w, h, header, hover, picked);

            if (color != 0)
            {
                bar(batcher, x, y, h, color);
            }

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.row(batcher, x, y, w, h, header, hover, picked);

            if (color != 0)
            {
                bar(batcher, x, y, h, color);
            }

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.row(batcher, x, y, w, h, header, hover, picked);

            if (color != 0)
            {
                bar(batcher, x, y, h, color);
            }

            return;
        }

        if (header)
        {
            wash(batcher, x, y, w, h, tint(color), HEADER_NEAR, HEADER_FAR);
        }

        if (picked)
        {
            wash(batcher, x, y, w, h, accent(), hover ? PICK_HOVER_NEAR : PICK_NEAR, PICK_FAR);
        }
        else if (hover)
        {
            wash(batcher, x, y, w, h, tint(color), HOVER_NEAR, HOVER_FAR);
        }

        int bar = color != 0 ? color : (picked ? accent() : 0);

        if (bar != 0)
        {
            bar(batcher, x, y, h, bar);
        }
    }

    public static void carried(Batcher2D batcher, int x, int y, int w, int h)
    {
        wash(batcher, x, y, w, h, accent(), CARRIED_NEAR, CARRIED_FAR);
    }

    public static void hover(Batcher2D batcher, int x, int y, int w, int h, int color)
    {
        if (ClassicTheme.on())
        {
            ClassicTheme.row(batcher, x, y, w, h, false, true, false);

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.row(batcher, x, y, w, h, false, true, false);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.row(batcher, x, y, w, h, false, true, false);

            return;
        }

        wash(batcher, x, y, w, h, tint(color), HOVER_NEAR, HOVER_FAR);
    }

    public static void swatch(Batcher2D batcher, int x, int y, int h, int color)
    {
        wash(batcher, x, y, SWATCH, h, color, SWATCH_NEAR, 0F);
        bar(batcher, x, y, h, color);
    }

    public static void cellWash(Batcher2D batcher, int x, int y, int w, int h, boolean hover, boolean lit)
    {
        if (ClassicTheme.on())
        {
            ClassicTheme.row(batcher, x, y, w, h, false, hover, lit);

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.row(batcher, x, y, w, h, false, hover, lit);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.row(batcher, x, y, w, h, false, hover, lit);

            return;
        }

        if (lit)
        {
            washUp(batcher, x, y, w, h, accent(), hover ? PICK_HOVER_NEAR : PICK_NEAR, PICK_FAR);
        }
        else if (hover)
        {
            washUp(batcher, x, y, w, h, accent(), HOVER_NEAR, HOVER_FAR);
        }
    }

    public static void cellBar(Batcher2D batcher, int x, int y, int w, int h)
    {
        batcher.box(x, y + h - STRIPE, x + w, y + h, Colors.A100 | accent());
    }

    public static void dropTarget(Batcher2D batcher, int x, int y, int w, int h)
    {
        int accent = accent();

        wash(batcher, x, y, w, h, accent, DROP_NEAR, DROP_FAR);
        bar(batcher, x, y, h, accent);
    }

    private static void bar(Batcher2D batcher, int x, int y, int h, int color)
    {
        batcher.box(x, y, x + STRIPE, y + h, Colors.A100 | color);
    }

    private static void wash(Batcher2D batcher, int x, int y, int w, int h, int color, float near, float far)
    {
        batcher.gradientHBox(x, y, x + w, y + h, Colors.setA(color, near), Colors.setA(color, far));
    }

    private static void washUp(Batcher2D batcher, int x, int y, int w, int h, int color, float near, float far)
    {
        batcher.gradientVBox(x, y, x + w, y + h, Colors.setA(color, far), Colors.setA(color, near));
    }

    private static int tint(int color)
    {
        return color == 0 ? accent() : color;
    }

    private static int accent()
    {
        return BBSSettings.primaryColor.get() & Colors.RGB;
    }
}
