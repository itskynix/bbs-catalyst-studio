package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public final class UITheme
{
    private static final int MODERN_BODY = 0xff151922;
    private static final int MODERN_TITLE = 0xff10131a;
    private static final int MODERN_EDGE = 0xff2a3140;
    private static final int MODERN_EDGE_FRONT = 0xff3a4458;
    private static final int MODERN_CONTROL = 0xff1e2330;
    private static final int MODERN_CONTROL_HOVER = 0xff272d3c;

    private static final int FLAT_BODY = 0xff181818;
    private static final int FLAT_TITLE = 0xff222222;
    private static final int FLAT_EDGE = 0xff0a0a0a;
    private static final int FLAT_CONTROL = 0xff2a2a2a;
    private static final int FLAT_CONTROL_HOVER = 0xff353535;

    private static final int CLOSE_RED = 0xffe81123;

    private UITheme()
    {}

    public static int get()
    {
        return BBSSettings.uiTheme();
    }

    public static boolean modern()
    {
        return get() == BBSSettings.THEME_MODERN;
    }

    public static boolean flat()
    {
        return get() == BBSSettings.THEME_FLAT;
    }

    public static boolean classic()
    {
        return get() == BBSSettings.THEME_CLASSIC;
    }

    public static boolean shadows()
    {
        if (NostalgiaTheme.on())
        {
            return false;
        }

        if (MinecraftTheme.on())
        {
            return false;
        }

        if (ClassicTheme.on())
        {
            return false;
        }

        return !flat();
    }

    public static int accent()
    {
        return Colors.A100 | BBSSettings.primaryColor.get();
    }

    public static void chrome(UIContext context, Area a, int titleHeight, int footerStart, boolean front)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.window(context.batcher, a, a.y + titleHeight, footerStart);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.window(context.batcher, a, a.y + titleHeight, footerStart);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.window(context.batcher, a, a.y + titleHeight, footerStart);

            return;
        }

        int r = GlassChrome.RADIUS;
        int titleEnd = a.y + titleHeight;
        Batcher2D b = context.batcher;
        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            GlassChrome.shadow(context, a.x, a.y, a.ex(), a.ey(), front ? 8 : 6, front ? 0.35F : 0.25F);
            RoundedDraw.band(b, a.x, a.y, a.ex(), a.ey(), r, RoundedDraw.ALL, a.y, titleEnd, MODERN_TITLE);
            RoundedDraw.band(b, a.x, a.y, a.ex(), a.ey(), r, RoundedDraw.ALL, titleEnd, footerStart, MODERN_BODY);
            RoundedDraw.band(b, a.x, a.y, a.ex(), a.ey(), r, RoundedDraw.ALL, footerStart, a.ey(), MODERN_TITLE);
            b.box(a.x + 1, titleEnd, a.ex() - 1, titleEnd + 1, MODERN_EDGE);

            if (footerStart < a.ey())
            {
                b.box(a.x + 1, footerStart, a.ex() - 1, footerStart + 1, MODERN_EDGE);
            }
        }
        else
        {
            b.box(a.x, a.y, a.ex(), titleEnd, FLAT_TITLE);
            b.box(a.x, titleEnd, a.ex(), footerStart, FLAT_BODY);
            b.box(a.x, footerStart, a.ex(), a.ey(), FLAT_TITLE);
            b.box(a.x, titleEnd, a.ex(), titleEnd + 1, FLAT_EDGE);

            if (footerStart < a.ey())
            {
                b.box(a.x, footerStart, a.ex(), footerStart + 1, FLAT_EDGE);
            }
        }

        RoundedDraw.end(b, opened);
    }

    public static void frame(UIContext context, Area a, boolean front)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.frame(context.batcher, a, front);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.frame(context.batcher, a.x, a.y, a.ex(), a.ey(), front);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.frame(context.batcher, a, front);

            return;
        }

        Batcher2D b = context.batcher;
        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), GlassChrome.RADIUS, RoundedDraw.ALL, front ? MODERN_EDGE_FRONT : MODERN_EDGE);
        }
        else
        {
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 0, RoundedDraw.ALL, front ? (accent() & 0xffffff | 0xff000000) : FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void close(Batcher2D batcher, Area a, boolean hover)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.close(batcher, a, hover);

            return;
        }

        if (MinecraftTheme.on())
        {
            if (hover)
            {
                batcher.box(a.x, a.y, a.ex(), a.ey(), CLOSE_RED);
                batcher.outline(a.x, a.y, a.ex(), a.ey(), MinecraftTheme.EDGE);
            }

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.close(batcher, a, hover);

            return;
        }

        if (!hover)
        {
            return;
        }

        RoundedDraw.band(batcher, a.x, a.y, a.ex(), a.ey(), GlassChrome.RADIUS - 1, RoundedDraw.TR, a.y, a.ey(), CLOSE_RED);
    }

    public static void button(Batcher2D b, Area a, int radius, boolean primary, boolean hover)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.button(b, a, primary, hover);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.button(b, a, primary, hover);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.button(b, a, primary, hover);

            return;
        }

        int accent = accent();
        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            int fill = primary ? (hover ? Colors.mulRGB(accent, 0.88F) : accent) : (hover ? MODERN_CONTROL_HOVER : MODERN_CONTROL);

            RoundedDraw.fill(b, a.x, a.y, a.ex(), a.ey(), Math.min(radius, 2), RoundedDraw.ALL, fill);

            if (!primary)
            {
                RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), Math.min(radius, 2), RoundedDraw.ALL, hover ? MODERN_EDGE_FRONT : MODERN_EDGE);
            }
        }
        else
        {
            int fill = primary ? (hover ? Colors.mulRGB(accent, 0.88F) : accent) : (hover ? FLAT_CONTROL_HOVER : FLAT_CONTROL);

            b.box(a.x, a.y, a.ex(), a.ey(), fill);
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 0, RoundedDraw.ALL, FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static int buttonText(boolean primary, int contrast)
    {
        if (NostalgiaTheme.on())
        {
            return primary ? 0xfffefefe : 0xff1c1c1c;
        }

        if (MinecraftTheme.on())
        {
            return Colors.WHITE;
        }

        if (ClassicTheme.on())
        {
            return Colors.WHITE;
        }

        return primary ? contrast : Colors.WHITE;
    }

    public static void toggle(Batcher2D b, int x, int y, int w, int h, boolean on, boolean hover, float slide)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.toggle(b, x, y, w, h, on, hover, slide);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.toggle(b, x, y, w, h, on, hover, slide);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.toggle(b, x, y, w, h, on, hover, slide);

            return;
        }

        int accent = accent();
        boolean opened = RoundedDraw.begin(b);
        boolean modern = modern();
        int r = modern ? h / 2 : 0;

        RoundedDraw.fill(b, x, y, x + w, y + h, r, RoundedDraw.ALL, on ? (hover ? Colors.mulRGB(accent, 0.9F) : accent) : (modern ? (hover ? MODERN_CONTROL_HOVER : MODERN_CONTROL) : 0xff111111));
        RoundedDraw.outline(b, x, y, x + w, y + h, r, RoundedDraw.ALL, on ? Colors.mulRGB(accent, 0.75F) : (modern ? MODERN_EDGE_FRONT : 0xff3a3a3a));

        int knob = h - 6;
        int kx = x + 3 + Math.round((w - h) * slide);

        RoundedDraw.fill(b, kx, y + 3, kx + knob, y + 3 + knob, modern ? knob / 2 : 0, RoundedDraw.ALL, on ? 0xffeef1f6 : (modern ? 0xff9aa3b2 : 0xffbbbbbb));

        RoundedDraw.end(b, opened);
    }

    public static void slider(Batcher2D b, int start, int end, int cy, int thumbX, boolean lit, int base)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.slider(b, start, end, cy, thumbX, lit);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.slider(b, start, end, cy, thumbX, lit);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.slider(b, start, end, cy, thumbX, lit);

            return;
        }

        int accent = accent();
        boolean opened = RoundedDraw.begin(b);
        boolean modern = modern();

        b.box(start, cy - 1, end, cy + 1, modern ? MODERN_EDGE_FRONT : 0xff111111);

        if (thumbX > start)
        {
            b.box(start, cy - 1, thumbX, cy + 1, accent);
        }

        int size = (lit ? base : base - 2) - 2;
        int x = thumbX - size / 2;
        int y = cy - size / 2;

        if (modern)
        {
            RoundedDraw.fill(b, x, y, x + size, y + size, size / 2, RoundedDraw.ALL, lit ? 0xffffffff : 0xffdfe3ea);
        }
        else
        {
            int tw = Math.max(4, size / 2);

            b.box(thumbX - tw / 2, cy - size / 2, thumbX - tw / 2 + tw, cy + size / 2, lit ? 0xffdddddd : 0xffaaaaaa);
            RoundedDraw.outline(b, thumbX - tw / 2, cy - size / 2, thumbX - tw / 2 + tw, cy + size / 2, 0, RoundedDraw.ALL, FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void textbox(Batcher2D b, Area a, int radius, boolean focused)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.textbox(b, a, focused);

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.textbox(b, a, focused);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.textbox(b, a, focused);

            return;
        }

        int accent = accent();
        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            RoundedDraw.fill(b, a.x, a.y, a.ex(), a.ey(), Math.min(radius, 2), RoundedDraw.ALL, 0xff0e1117);
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), Math.min(radius, 2), RoundedDraw.ALL, focused ? accent : MODERN_EDGE);
        }
        else
        {
            b.box(a.x, a.y, a.ex(), a.ey(), 0xff0a0a0a);
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 0, RoundedDraw.ALL, focused ? accent : 0xff333333);
        }

        RoundedDraw.end(b, opened);
    }

    public static void menu(UIContext context, Area a, int radius)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.menu(context.batcher, a.x, a.y, a.ex(), a.ey());

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.tooltip(context.batcher, a.x, a.y, a.ex(), a.ey());

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.menu(context.batcher, a.x, a.y, a.ex(), a.ey());

            return;
        }

        Batcher2D b = context.batcher;
        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            GlassChrome.shadow(context, a.x, a.y, a.ex(), a.ey(), 6, 0.35F);
            RoundedDraw.fill(b, a.x, a.y, a.ex(), a.ey(), radius, RoundedDraw.ALL, MODERN_BODY);
        }
        else
        {
            b.box(a.x, a.y, a.ex(), a.ey(), FLAT_TITLE);
        }

        RoundedDraw.end(b, opened);
    }

    public static boolean floating(UIContext context, int x1, int y1, int x2, int y2)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.menu(context.batcher, x1, y1, x2, y2);

            return true;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.tooltip(context.batcher, x1, y1, x2, y2);

            return true;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.menu(context.batcher, x1, y1, x2, y2);

            return true;
        }

        return false;
    }

    public static void menuFrame(Batcher2D b, Area a, int radius)
    {
        if (NostalgiaTheme.on())
        {
            return;
        }

        if (MinecraftTheme.on())
        {
            return;
        }

        if (ClassicTheme.on())
        {
            return;
        }

        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), radius, RoundedDraw.ALL, MODERN_EDGE);
        }
        else
        {
            RoundedDraw.outline(b, a.x, a.y, a.ex(), a.ey(), 0, RoundedDraw.ALL, FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void pill(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.pill(b, x1, y1, x2, y2);

            return;
        }

        if (MinecraftTheme.on())
        {
            b.box(x1, y1, x2, y2, 0x55ffffff);
            b.outline(x1, y1, x2, y2, MinecraftTheme.FIELD_RIM);

            return;
        }

        if (ClassicTheme.on())
        {
            ClassicTheme.pill(b, x1, y1, x2, y2);

            return;
        }

        boolean opened = RoundedDraw.begin(b);

        if (modern())
        {
            RoundedDraw.fill(b, x1, y1, x2, y2, 2, RoundedDraw.ALL, 0xff232938);
        }
        else
        {
            b.box(x1, y1, x2, y2, Colors.setA(accent(), 0.45F));
        }

        RoundedDraw.end(b, opened);
    }

    public static int separator()
    {
        if (NostalgiaTheme.on())
        {
            return NostalgiaTheme.LINE;
        }

        if (MinecraftTheme.on())
        {
            return MinecraftTheme.RIM;
        }

        if (ClassicTheme.on())
        {
            return ClassicTheme.LINE;
        }

        return modern() ? MODERN_EDGE : 0xff333333;
    }
}
