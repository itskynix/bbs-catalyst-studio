package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;

/**
 * "Nostalji" interface theme: a 2000s desktop look with glossy title bars,
 * cream bodies and green main actions, in three colour schemes (blue, silver,
 * olive). Everything here is drawn from scratch.
 */
public final class NostalgiaTheme
{
    public static final int LINE = 0xffaca899;
    public static final int FIELD_LINE = 0xff7f9db9;
    public static final int NEAR_WHITE = 0xfffefefe;
    public static final int DARK_INK = 0xff1c1c1c;

    private static final int BUTTON_EDGE = 0xff003c74;
    private static final int GREEN_EDGE = 0xff1d6a10;
    private static final int HOVER_EDGE = 0xfff0a830;

    private static final float[] GEL_POS = {0F, 0.12F, 0.55F, 0.85F, 1F};
    private static final float[] CREAM_AT = {0F, 0.7F, 1F};

    private static final int[] GREEN_STOPS = {0xffaef08a, 0xff4fb52d, 0xff3a9a1e};
    private static final float[] GREEN_AT = {0F, 0.6F, 1F};

    private static final int[] TAB_ON = {0xff5aa0ff, 0xff1a6cf0, 0xff0a58dc};
    private static final int[] TAB_OFF = {0xff2d63c4, 0xff1e50b0, 0xff1a47a0};
    private static final float[] TAB_AT = {0F, 0.5F, 1F};

    private static final Palette[] PALETTES = {
        new Palette(
            new int[] {0xff4d96ff, 0xff1569ea, 0xff0a58dc, 0xff0b60e4, 0xff0a4ec8},
            0xff0a49d6, 0xff0a2f9a, 0xffece9d8, 0xffd6d2bf, NEAR_WHITE,
            0xff316ac5, 0xff4a82da, 0xff6a96e0, 0xfff2f6fd, 0xffc4d4f2, 0xfffafbfd, 0xffd5d9e2
        ),
        new Palette(
            new int[] {0xfffbfcfe, 0xffe7eaf1, 0xffd3d8e4, 0xffdde1ea, 0xffc3c9d8},
            0xff8d97b0, 0xff6b7590, 0xfff5f6f9, 0xffe3e6ee, DARK_INK,
            0xff3d6cc0, 0xff5580d0, 0xff7c9fdc, 0xfffafbfd, 0xffd9deea, 0xffffffff, 0xffdfe2e8
        ),
        new Palette(
            new int[] {0xffc4d49a, 0xff9bb26a, 0xff879f55, 0xff8ea75c, 0xff748c46},
            0xff6b7f3c, 0xff4d5e2a, 0xffeef0e0, 0xffd9dcc4, NEAR_WHITE,
            0xff6b7f3c, 0xff7f9449, 0xff9fb36e, 0xfff3f5e8, 0xffcdd5ae, 0xfffbfcf6, 0xffdadfcb
        )
    };

    private static final class Palette
    {
        final int[] gel;
        final int frame;
        final int frameDark;
        final int cream;
        final int creamDark;
        final int ink;
        final int select;
        final int selectHover;
        final int hover;
        final int dockTop;
        final int dockBottom;
        final int backdropTop;
        final int backdropBottom;
        final int[] creamStops;

        Palette(int[] gel, int frame, int frameDark, int cream, int creamDark, int ink, int select, int selectHover, int hover, int dockTop, int dockBottom, int backdropTop, int backdropBottom)
        {
            this.gel = gel;
            this.frame = frame;
            this.frameDark = frameDark;
            this.cream = cream;
            this.creamDark = creamDark;
            this.ink = ink;
            this.select = select;
            this.selectHover = selectHover;
            this.hover = hover;
            this.dockTop = dockTop;
            this.dockBottom = dockBottom;
            this.backdropTop = backdropTop;
            this.backdropBottom = backdropBottom;
            this.creamStops = new int[] {0xffffffff, cream, creamDark};
        }
    }

    private NostalgiaTheme()
    {}

    private static Palette pal()
    {
        return PALETTES[Math.max(0, Math.min(PALETTES.length - 1, BBSSettings.nostalgiaScheme()))];
    }

    public static boolean on()
    {
        return BBSSettings.uiTheme() == BBSSettings.THEME_NOSTALGIA;
    }

    public static int titleInk()
    {
        return pal().ink;
    }

    private static int lerp(int a, int b, float t)
    {
        int out = 0;

        for (int shift = 0; shift <= 24; shift += 8)
        {
            int ca = (a >>> shift) & 0xff;
            int cb = (b >>> shift) & 0xff;

            out |= (Math.round(ca + (cb - ca) * t) & 0xff) << shift;
        }

        return out;
    }

    private static int sample(int[] stops, float[] at, float t)
    {
        for (int i = 1; i < stops.length; i++)
        {
            if (t <= at[i])
            {
                float local = (t - at[i - 1]) / Math.max(0.0001F, at[i] - at[i - 1]);

                return lerp(stops[i - 1], stops[i], local);
            }
        }

        return stops[stops.length - 1];
    }

    private static void ramp(Batcher2D b, int x1, int y1, int x2, int y2, int r, int corners, int[] stops, float[] at)
    {
        int h = y2 - y1;

        if (h <= 0 || x2 <= x1)
        {
            return;
        }

        boolean opened = RoundedDraw.begin(b);

        for (int k = 0; k < h; k++)
        {
            RoundedDraw.band(b, x1, y1, x2, y2, r, corners, y1 + k, y1 + k + 1, sample(stops, at, (k + 0.5F) / h));
        }

        RoundedDraw.end(b, opened);
    }

    public static void gel(Batcher2D b, int x1, int y1, int x2, int y2, int r, int corners)
    {
        ramp(b, x1, y1, x2, y2, r, corners, pal().gel, GEL_POS);
    }

    public static void backdrop(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        Palette p = pal();

        b.gradientVBox(x1, y1, x2, y2, p.backdropTop, p.backdropBottom);
    }

    public static boolean surface(Batcher2D b, float x1, float y1, float x2, float y2, int color)
    {
        if (!on() || color != BBSSettings.deepSurface() || x2 - x1 < 16F || y2 - y1 < 16F)
        {
            return false;
        }

        Palette p = pal();

        b.gradientVBox(x1, y1, x2, y2, p.backdropTop, p.backdropBottom);

        return true;
    }

    public static void window(Batcher2D b, Area a, int titleEnd, int footerStart)
    {
        Palette p = pal();
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, a.x, a.y, a.ex(), a.ey(), 6, RoundedDraw.ALL, p.frame);
        RoundedDraw.end(b, opened);

        b.box(a.x + 3, titleEnd, a.ex() - 3, footerStart, p.cream);

        gel(b, a.x, a.y, a.ex(), titleEnd, 6, RoundedDraw.TOP);
        b.box(a.x + 1, a.y + 1, a.ex() - 1, a.y + 2, 0x66ffffff);

        if (footerStart < a.ey())
        {
            b.box(a.x + 3, footerStart, a.ex() - 3, a.ey() - 3, p.creamDark);
            b.box(a.x + 3, footerStart, a.ex() - 3, footerStart + 1, LINE);
        }
    }

    public static void frame(Batcher2D b, Area a, boolean front)
    {
        Palette p = pal();
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 4, RoundedDraw.ALL, front ? p.frame : p.frameDark);
        RoundedDraw.outline(b, a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, 3, RoundedDraw.ALL, p.frame);
        RoundedDraw.end(b, opened);
    }

    public static void close(Batcher2D b, Area a, boolean hover)
    {
        int x1 = a.x + 4;
        int y1 = a.y + 3;
        int x2 = a.ex() - 4;
        int y2 = a.ey() - 3;
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, x1, y1, x2, y2, 3, RoundedDraw.ALL, hover ? 0xffff8a66 : 0xffe0562e);
        RoundedDraw.band(b, x1, y1, x2, y2, 3, RoundedDraw.ALL, y1, y1 + (y2 - y1) / 2, hover ? 0xffffa889 : 0xffee7a52);
        RoundedDraw.outline(b, x1, y1, x2, y2, 3, RoundedDraw.ALL, 0xffffffff);
        RoundedDraw.end(b, opened);
    }

    public static void button(Batcher2D b, Area a, boolean primary, boolean hover)
    {
        int[] stops = primary ? GREEN_STOPS : pal().creamStops;
        float[] at = primary ? GREEN_AT : CREAM_AT;

        ramp(b, a.x, a.y, a.ex(), a.ey(), 3, RoundedDraw.ALL, stops, at);

        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 3, RoundedDraw.ALL, primary ? GREEN_EDGE : BUTTON_EDGE);

        if (hover)
        {
            RoundedDraw.outline(b, a.x + 1, a.y + 1, a.ex() - 1, a.ey() - 1, 2, RoundedDraw.ALL, HOVER_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void toggle(Batcher2D b, int x, int y, int w, int h, boolean on, boolean hover, float slide)
    {
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, x, y, x + w, y + h, 3, RoundedDraw.ALL, on ? 0xff4fb52d : 0xffffffff);
        RoundedDraw.outline(b, x, y, x + w, y + h, 3, RoundedDraw.ALL, on ? GREEN_EDGE : FIELD_LINE);
        RoundedDraw.end(b, opened);

        int knob = h - 4;
        int kx = x + 2 + Math.round((w - h) * slide);

        ramp(b, kx, y + 2, kx + knob, y + 2 + knob, 2, RoundedDraw.ALL, pal().creamStops, CREAM_AT);
        b.outline(kx, y + 2, kx + knob, y + 2 + knob, hover ? HOVER_EDGE : BUTTON_EDGE);
    }

    public static void slider(Batcher2D b, int start, int end, int cy, int thumbX, boolean lit)
    {
        b.box(start, cy - 2, end, cy + 2, 0xffffffff);
        b.outline(start, cy - 2, end, cy + 2, FIELD_LINE);

        if (thumbX > start)
        {
            b.box(start + 1, cy - 1, thumbX, cy + 1, pal().select);
        }

        ramp(b, thumbX - 4, cy - 8, thumbX + 4, cy + 8, 2, RoundedDraw.ALL, pal().creamStops, CREAM_AT);
        b.outline(thumbX - 4, cy - 8, thumbX + 4, cy + 8, lit ? HOVER_EDGE : BUTTON_EDGE);
    }

    public static void textbox(Batcher2D b, Area a, boolean focused)
    {
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, a.x, a.y, a.ex(), a.ey(), 2, RoundedDraw.ALL, 0xffffffff);
        RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 2, RoundedDraw.ALL, focused ? pal().select : FIELD_LINE);
        RoundedDraw.end(b, opened);
    }

    public static void menu(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        b.box(x1 + 2, y1 + 2, x2 + 2, y2 + 2, 0x40000000);
        b.box(x1, y1, x2, y2, 0xffffffff);
        b.outline(x1, y1, x2, y2, LINE);
    }

    public static void pill(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, x1, y1, x2, y2, 2, RoundedDraw.ALL, pal().select);
        RoundedDraw.end(b, opened);
    }

    public static void header(Batcher2D b, Area area, int height)
    {
        gel(b, area.x, area.y, area.ex(), area.y + height, 5, RoundedDraw.TOP);
        b.box(area.x + 1, area.y + 1, area.ex() - 1, area.y + 2, 0x55ffffff);
    }

    public static void row(Batcher2D b, int x, int y, int w, int h, boolean header, boolean hover, boolean picked)
    {
        Palette p = pal();

        if (header)
        {
            b.box(x, y, x + w, y + h, 0x22000000);
        }

        if (picked)
        {
            b.box(x, y, x + w, y + h, hover ? p.selectHover : p.select);
        }
        else if (hover)
        {
            b.box(x, y, x + w, y + h, p.hover);
        }
    }

    public static void tab(Batcher2D b, Area a, boolean selected, boolean hover)
    {
        ramp(b, a.x, a.y + 1, a.ex(), a.ey(), 5, RoundedDraw.TOP, selected ? TAB_ON : TAB_OFF, TAB_AT);

        if (hover && !selected)
        {
            b.box(a.x + 2, a.y + 1, a.ex() - 2, a.y + 2, 0x66ffffff);
        }
    }

    public static void selection(Batcher2D b, Area a)
    {
        int select = pal().select;

        b.box(a.x, a.y, a.ex(), a.ey(), (select & 0xffffff) | 0x40000000);
        b.outline(a.x, a.y, a.ex(), a.ey(), select);
    }

    public static void scrollbar(Batcher2D b, int x1, int y1, int x2, int y2, boolean active)
    {
        b.box(x1, y1, x2, y2, active ? 0xff8aabef : 0xffc2d3fc);
        b.outline(x1, y1, x2, y2, FIELD_LINE);
    }

    public static void dock(Batcher2D b, Area a)
    {
        Palette p = pal();

        b.gradientVBox(a.x, a.y, a.ex(), a.ey(), p.dockTop, p.dockBottom);
        b.box(a.x, a.y, a.ex(), a.y + 1, p.frame);
    }

    public static int remapInk(int color)
    {
        int rgb = color & 0xffffff;

        if (rgb == (NEAR_WHITE & 0xffffff))
        {
            return color;
        }

        int r = (rgb >> 16) & 0xff;
        int g = (rgb >> 8) & 0xff;
        int b = rgb & 0xff;

        if (Math.min(r, Math.min(g, b)) < 0xb0)
        {
            return color;
        }

        float a = (color >>> 24) / 255F;
        int alpha = Math.round(Math.min(1F, 0.45F + 0.55F * a) * 255F);

        return (alpha << 24) | (DARK_INK & 0xffffff);
    }

    public static int remapFill(int color)
    {
        if (!on())
        {
            return color;
        }

        int a = color >>> 24;
        int r = (color >> 16) & 0xff;
        int g = (color >> 8) & 0xff;
        int b = color & 0xff;
        float lum = (0.299F * r + 0.587F * g + 0.114F * b) / 255F;

        if (a < 0x80 || lum < 0.045F || lum > 0.22F || b <= r + 3)
        {
            return color;
        }

        float v = 0.97F - lum * 0.9F;

        return (Math.max(a, 0xd8) << 24) | (Math.round(v * 0.94F * 255F) << 16) | (Math.round(v * 0.97F * 255F) << 8) | Math.round(v * 255F);
    }

    public static void panel(Batcher2D b, Area a)
    {
        Palette p = pal();

        b.gradientVBox(a.x, a.y, a.ex(), a.ey(), p.dockTop, p.dockBottom);
        b.box(a.ex() - 1, a.y, a.ex(), a.ey(), p.frame);
    }

    public static void card(Batcher2D b, Area a, boolean hover)
    {
        b.box(a.x + 2, a.y + 2, a.ex() + 2, a.ey() + 2, 0x22000000);
        b.box(a.x, a.y, a.ex(), a.ey(), hover ? 0xfffffbf0 : 0xfff9faff);
        b.outline(a.x, a.y, a.ex(), a.ey(), hover ? HOVER_EDGE : FIELD_LINE);
    }

    public static void slot(Batcher2D b, int x, int y, int w, int h)
    {
        boolean opened = RoundedDraw.begin(b);

        RoundedDraw.fill(b, x + 1, y + 1, x + w - 1, y + h - 1, 3, RoundedDraw.ALL, 0x88ffffff);
        RoundedDraw.outline(b, x + 1, y + 1, x + w - 1, y + h - 1, 3, RoundedDraw.ALL, 0x668aa4d4);
        RoundedDraw.end(b, opened);
    }
}
