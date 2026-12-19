package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public final class ClassicTheme
{
    public static final int LINE = 0xff2a2a2a;
    public static final int BAR = 0xff111111;
    public static final int EDGE = 0xff222222;
    public static final int BLACK = 0xff000000;
    public static final int FIELD_RIM = 0xffa0a0a0;
    public static final int SECONDARY = 0xff444444;
    public static final int SECONDARY_HOVER = 0xff555555;
    public static final int BODY = 0xe6000000;

    private static final int CLOSE_RED = 0xffe81123;
    private static final int SWITCH_W = 16;
    private static final int SWITCH_H = 10;
    private static final int CHECK = 11;

    private ClassicTheme()
    {}

    public static boolean on()
    {
        return BBSSettings.uiTheme() == BBSSettings.THEME_CLASSIC;
    }

    public static int accent()
    {
        return UITheme.accent();
    }

    public static int accentAlpha(float alpha)
    {
        return Colors.setA(UITheme.accent(), alpha);
    }

    public static boolean borders()
    {
        return BBSSettings.classicBorders != null && BBSSettings.classicBorders.get();
    }

    public static boolean checkboxes()
    {
        return BBSSettings.classicCheckboxes != null && BBSSettings.classicCheckboxes.get();
    }

    public static void window(Batcher2D b, Area a, int titleEnd, int footerStart)
    {
        b.box(a.x, a.y, a.ex(), titleEnd, BAR);
        b.box(a.x, titleEnd, a.ex(), footerStart, BODY);
        b.box(a.x, titleEnd, a.ex(), titleEnd + 1, EDGE);

        if (footerStart < a.ey())
        {
            b.box(a.x, footerStart, a.ex(), a.ey(), BAR);
            b.box(a.x, footerStart, a.ex(), footerStart + 1, EDGE);
        }
    }

    public static void frame(Batcher2D b, Area a, boolean front)
    {
        b.outline(a.x, a.y, a.ex(), a.ey(), front ? accentAlpha(0.67F) : EDGE);
    }

    public static void close(Batcher2D b, Area a, boolean hover)
    {
        if (hover)
        {
            b.box(a.x, a.y, a.ex(), a.ey(), CLOSE_RED);
        }
    }

    private static void fill(Batcher2D b, Area a, int color)
    {
        if (borders())
        {
            b.box(a.x, a.y, a.ex(), a.ey(), BLACK);
            b.box(a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, color);
        }
        else
        {
            b.box(a.x, a.y, a.ex(), a.ey(), color);
        }
    }

    public static void button(Batcher2D b, Area a, boolean primary, boolean hover)
    {
        int color;

        if (primary)
        {
            color = hover ? Colors.mulRGB(accent(), 0.85F) : accent();
        }
        else
        {
            color = hover ? SECONDARY_HOVER : SECONDARY;
        }

        fill(b, a, color);
    }

    public static void coloredButton(Batcher2D b, Area a, int color)
    {
        fill(b, a, color | Colors.A100);
    }

    public static void toggle(Batcher2D b, int x, int y, int w, int h, boolean on, boolean hover, float slide)
    {
        int cy = y + h / 2;
        int fill = on ? accent() : (hover ? 0xff3a3a3a : SECONDARY);

        if (hover && on)
        {
            fill = Colors.mulRGB(fill, 0.85F);
        }

        if (checkboxes())
        {
            int cx = x + w - CHECK - 2;
            int top = cy - CHECK / 2;

            b.box(cx, top, cx + CHECK, top + CHECK, BLACK);
            b.box(cx + 1, top + 1, cx + CHECK - 1, top + CHECK - 1, on ? fill : SECONDARY);

            if (on)
            {
                b.text("x", cx + 3, top + 2, Colors.WHITE, true);
            }

            return;
        }

        int sx = x + w - SWITCH_W - 2;
        int sy = cy - SWITCH_H / 2;

        b.box(sx, sy, sx + SWITCH_W, sy + SWITCH_H, BLACK);
        b.box(sx + 1, sy + 1, sx + SWITCH_W - 1, sy + SWITCH_H - 1, fill);

        if (on)
        {
            b.gradientHBox(sx + 1, sy + 1, sx + SWITCH_W / 2, sy + SWITCH_H - 1, 0x66ffffff, 0x00ffffff);
        }
        else
        {
            b.gradientHBox(sx + SWITCH_W / 2, sy + 1, sx + SWITCH_W - 1, sy + SWITCH_H - 1, 0x00000000, 0x66000000);
        }

        int kx = sx + 2 + Math.round((SWITCH_W - 4) * slide);

        b.box(kx - 4, cy - 8, kx + 4, cy + 8, BLACK);
        b.box(kx - 3, cy - 7, kx + 3, cy + 7, 0xffffffff);
        b.box(kx - 2, cy - 6, kx + 3, cy + 7, 0xff888888);
        b.box(kx - 2, cy - 6, kx + 2, cy + 6, 0xffbbbbbb);
    }

    public static void slider(Batcher2D b, int start, int end, int cy, int thumbX, boolean lit)
    {
        b.box(start, cy - 1, end, cy + 1, 0xff333333);

        if (thumbX > start)
        {
            b.box(start, cy - 1, thumbX, cy + 1, accent());
        }

        b.box(thumbX - 3, cy - 7, thumbX + 3, cy + 7, BLACK);
        b.box(thumbX - 2, cy - 6, thumbX + 2, cy + 6, lit ? 0xffdddddd : 0xffbbbbbb);
    }

    public static void textbox(Batcher2D b, Area a, boolean focused)
    {
        if (focused)
        {
            b.box(a.x, a.y, a.ex(), a.ey(), FIELD_RIM);
            b.box(a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, BLACK);
        }
        else
        {
            b.box(a.x, a.y, a.ex(), a.ey(), BLACK);
        }
    }

    public static void menu(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        b.box(x1, y1, x2, y2, BLACK);
        b.outline(x1, y1, x2, y2, EDGE);
    }

    public static void tooltip(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        b.box(x1, y1, x2, y2, BLACK);
        b.outline(x1, y1, x2, y2, accent());
    }

    public static void pill(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        b.box(x1, y1, x2, y2, accentAlpha(0.5F));
    }

    public static void header(Batcher2D b, Area area, int height)
    {
        b.box(area.x, area.y, area.ex(), area.y + height, BAR);
        b.box(area.x, area.y + height - 1, area.ex(), area.y + height, EDGE);
    }

    public static void row(Batcher2D b, int x, int y, int w, int h, boolean header, boolean hover, boolean picked)
    {
        if (header)
        {
            b.box(x, y, x + w, y + h, 0x66000000);
        }

        if (picked)
        {
            b.box(x, y, x + w, y + h, accentAlpha(hover ? 0.62F : 0.5F));
        }
        else if (hover)
        {
            b.box(x, y, x + w, y + h, 0x24ffffff);
        }
    }

    public static void tab(Batcher2D b, Area a, boolean selected, boolean hover)
    {
        if (selected)
        {
            b.box(a.x, a.y, a.ex(), a.ey(), accent());
        }
        else
        {
            b.box(a.x, a.y, a.ex(), a.ey(), hover ? 0xff333333 : EDGE);
        }
    }

    public static void selection(Batcher2D b, Area a)
    {
        b.box(a.x, a.y, a.ex(), a.ey(), accentAlpha(0.27F));
        b.outline(a.x, a.y, a.ex(), a.ey(), accent());
    }

    public static void slot(Batcher2D b, int x, int y, int w, int h)
    {
        b.box(x, y, x + w, y + h, BLACK);
        b.outline(x, y, x + w, y + h, LINE);
    }

    public static void scrollbar(Batcher2D b, int x1, int y1, int x2, int y2, boolean active)
    {
        b.box(x1, y1, x2, y2, active ? 0xffeeeeee : 0xffaaaaaa);
        b.box(x1 + 1, y1 + 1, x2, y2, 0xff666666);
        b.box(x1 + 1, y1 + 1, x2 - 1, y2 - 1, active ? 0xffcccccc : 0xff999999);
    }

    public static void strip(Batcher2D b, Area a)
    {
        b.box(a.x, a.y, a.ex(), a.ey(), BAR);
    }

    public static void stripSelected(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        b.box(x1, y1, x2, y2, accentAlpha(0.67F));
    }
}
