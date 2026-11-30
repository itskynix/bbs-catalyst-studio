package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public class GlassChrome
{
    public static final int RADIUS = 6;
    public static final int BORDER = 0xff2a3444;

    public static final int BODY = 0xe011161f;
    public static final int TITLE_BAR = 0xe6161d29;
    public static final int FOOTER = 0xe60d1118;

    public static void paint(UIContext context, Area a, int titleHeight, int footerStart, boolean front)
    {
        UITheme.chrome(context, a, titleHeight, footerStart, front);
    }

    private static final int SHADOW_RINGS = 4;

    public static void shadow(UIContext context, int x1, int y1, int x2, int y2, int size, float alpha)
    {
        if (!UITheme.shadows())
        {
            return;
        }

        int step = Math.max(1, (size + SHADOW_RINGS - 1) / SHADOW_RINGS);
        boolean opened = RoundedDraw.begin(context.batcher);

        for (int k = 0, d = 0; k < SHADOW_RINGS && d < size; k++, d += step)
        {
            float fade = 1F - k / (float) SHADOW_RINGS;
            int color = Colors.setA(0, alpha * fade * fade);

            RoundedDraw.ring(context.batcher, x1 - d, y1 - d, x2 + d, y2 + d, RADIUS + d, step, color);
        }

        RoundedDraw.end(context.batcher, opened);
    }

    public static final int FLASH = 0xe81123;

    public static void flash(UIContext context, Area a, float intensity)
    {
        if (intensity <= 0F)
        {
            return;
        }

        int color = Colors.setA(FLASH, Math.min(1F, intensity));
        boolean opened = RoundedDraw.begin(context.batcher);

        RoundedDraw.outline(context.batcher, a.x - 1, a.y - 1, a.ex() + 1, a.ey() + 1, RADIUS + 1, RoundedDraw.ALL, color);
        RoundedDraw.outline(context.batcher, a.x, a.y, a.ex(), a.ey(), RADIUS, RoundedDraw.ALL, color);
        RoundedDraw.end(context.batcher, opened);
    }

    public static void frame(UIContext context, Area a, boolean front)
    {
        UITheme.frame(context, a, front);
    }
}
