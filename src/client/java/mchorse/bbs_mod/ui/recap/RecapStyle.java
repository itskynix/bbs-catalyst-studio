package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.windows.RoundedDraw;
import mchorse.bbs_mod.ui.framework.elements.windows.UITheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public final class RecapStyle
{
    private static final int MODERN_HEADER = 0xff10131a;
    private static final int MODERN_BODY = 0xff151922;
    private static final int MODERN_WELL = 0xff0d1016;
    private static final int MODERN_EDGE = 0xff2a3140;
    private static final int MODERN_EDGE_FRONT = 0xff3a4458;

    private static final int FLAT_HEADER = 0xff222222;
    private static final int FLAT_BODY = 0xff181818;
    private static final int FLAT_WELL = 0xff0e0e0e;
    private static final int FLAT_EDGE = 0xff0a0a0a;

    private static final int INK = 0xff0f2742;

    private RecapStyle()
    {}

    public static boolean light()
    {
        return false;
    }

    public static int radius()
    {
        if (mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme.on())
        {
            return 0;
        }

        if (UITheme.flat() || UITheme.classic())
        {
            return 0;
        }

        return UITheme.modern() ? 2 : 6;
    }

    public static int text()
    {
        return light() ? INK : Colors.WHITE;
    }

    public static int dim()
    {
        return light() ? Colors.setA(INK, 0.62F) : Colors.setA(Colors.WHITE, 0.55F);
    }

    public static int faint()
    {
        return light() ? Colors.setA(INK, 0.38F) : Colors.setA(Colors.WHITE, 0.32F);
    }

    public static int header()
    {
        return Colors.WHITE;
    }

    public static boolean headerShadow()
    {
        return light();
    }

    public static int accent()
    {
        return UITheme.accent();
    }

    public static int red()
    {
        return light() ? 0xffd32f2f : 0xffff5252;
    }

    public static int marker()
    {
        return light() ? 0xffe08a00 : 0xffffc857;
    }

    public static int dimension(String id)
    {
        if (id == null)
        {
            return faint();
        }

        switch (id)
        {
            case "minecraft:overworld": return light() ? 0xff3a9a48 : 0xff5cc46a;
            case "minecraft:the_nether": return light() ? 0xffc0392b : 0xffff6b5b;
            case "minecraft:the_end": return light() ? 0xff8e6cc8 : 0xffc9a8ff;
            default:
            {
                float hue = (id.hashCode() & 0xffff) / 65535F;

                return 0xff000000 | (java.awt.Color.HSBtoRGB(hue, 0.55F, light() ? 0.7F : 0.95F) & 0xffffff);
            }
        }
    }

    public static void backdrop(Batcher2D b, Area a)
    {
        if (light())
        {
            b.gradientVBox(a.x, a.y, a.ex(), a.ey(), 0xff9fd4f5, 0xffd9eefb);
        }
        else if (UITheme.modern())
        {
            b.box(a.x, a.y, a.ex(), a.ey(), 0xff0b0d12);
        }
        else if (UITheme.flat() || UITheme.classic())
        {
            b.box(a.x, a.y, a.ex(), a.ey(), 0xff101010);
        }
        else
        {
            b.gradientVBox(a.x, a.y, a.ex(), a.ey(), 0xff0c111b, 0xff070a10);
        }
    }

    public static void surface(Batcher2D b, int x1, int y1, int x2, int y2, int header, boolean front)
    {
        surface(b, x1, y1, x2, y2, header, front, radius());
    }

    public static void bar(Batcher2D b, int x1, int y1, int x2, int y2, int pad)
    {
        surface(b, x1, y1, x2, y2, 0, false, radius() == 0 ? 0 : radius() + pad);
    }

    private static void surface(Batcher2D b, int x1, int y1, int x2, int y2, int header, boolean front, int r)
    {
        int split = Math.min(y2, y1 + header);
        boolean opened = RoundedDraw.begin(b);

        if (UITheme.modern())
        {
            shadow(b, x1, y1, x2, y2, front ? 6 : 4, front ? 0.3F : 0.2F);

            if (header > 0)
            {
                RoundedDraw.band(b, x1, y1, x2, y2, r, RoundedDraw.ALL, y1, split, MODERN_HEADER);
                b.box(x1 + 1, split, x2 - 1, split + 1, MODERN_EDGE);
            }

            RoundedDraw.band(b, x1, y1, x2, y2, r, RoundedDraw.ALL, split + (header > 0 ? 1 : 0), y2, MODERN_BODY);
            RoundedDraw.outline(b, x1, y1, x2, y2, r, RoundedDraw.ALL, front ? MODERN_EDGE_FRONT : MODERN_EDGE);
        }
        else
        {
            if (header > 0)
            {
                b.box(x1, y1, x2, split, FLAT_HEADER);
                b.box(x1, split, x2, split + 1, FLAT_EDGE);
            }

            b.box(x1, split + (header > 0 ? 1 : 0), x2, y2, FLAT_BODY);
            RoundedDraw.outline(b, x1, y1, x2, y2, 0, RoundedDraw.ALL, front ? (accent() & 0xffffff | 0xff000000) : FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void surface(Batcher2D b, Area a, int header, boolean front)
    {
        surface(b, a.x, a.y, a.ex(), a.ey(), header, front);
    }

    public static void well(Batcher2D b, int x1, int y1, int x2, int y2)
    {
        int r = Math.max(0, radius() - 2);
        boolean opened = RoundedDraw.begin(b);

        if (UITheme.modern())
        {
            RoundedDraw.fill(b, x1, y1, x2, y2, r, RoundedDraw.ALL, MODERN_WELL);
            RoundedDraw.outline(b, x1, y1, x2, y2, r, RoundedDraw.ALL, MODERN_EDGE);
        }
        else
        {
            b.box(x1, y1, x2, y2, FLAT_WELL);
            RoundedDraw.outline(b, x1, y1, x2, y2, 0, RoundedDraw.ALL, FLAT_EDGE);
        }

        RoundedDraw.end(b, opened);
    }

    public static void well(Batcher2D b, Area a)
    {
        well(b, a.x, a.y, a.ex(), a.ey());
    }

    public static void button(Batcher2D b, int x1, int y1, int x2, int y2, boolean primary, boolean hover)
    {
        Area area = new Area();

        area.set(x1, y1, x2 - x1, y2 - y1);
        UITheme.button(b, area, Math.min(radius(), (y2 - y1) / 2), primary, hover);
    }

    public static int buttonIcon(boolean primary, boolean enabled)
    {
        if (!enabled)
        {
            return light() ? Colors.setA(INK, 0.3F) : 0x50ffffff;
        }

        if (light())
        {
            return primary ? Colors.WHITE : INK;
        }

        return Colors.WHITE;
    }

    public static void row(Batcher2D b, int x1, int y1, int x2, int y2, boolean picked, boolean hover)
    {
        int r = Math.max(0, radius() - 2);
        boolean opened = RoundedDraw.begin(b);

        if (picked)
        {
            UITheme.pill(b, x1, y1, x2, y2);

            if (!light())
            {
                RoundedDraw.outline(b, x1, y1, x2, y2, r, RoundedDraw.ALL, Colors.setA(accent(), 0.8F));
            }
        }
        else if (UITheme.modern())
        {
            RoundedDraw.fill(b, x1, y1, x2, y2, r, RoundedDraw.ALL, hover ? 0xff1e2330 : 0xff171b24);
        }
        else
        {
            b.box(x1, y1, x2, y2, hover ? 0xff2a2a2a : 0xff1e1e1e);
        }

        RoundedDraw.end(b, opened);
    }

    public static int divider()
    {
        return UITheme.separator();
    }

    public static void shadow(Batcher2D b, int x1, int y1, int x2, int y2, int size, float alpha)
    {
        if (!UITheme.shadows() || size <= 0)
        {
            return;
        }

        int rings = 4;
        int step = Math.max(1, (size + rings - 1) / rings);
        int r = radius();

        for (int k = 0, d = 0; k < rings && d < size; k++, d += step)
        {
            float fade = 1F - k / (float) rings;

            RoundedDraw.ring(b, x1 - d, y1 - d, x2 + d, y2 + d, r + d, step, Colors.setA(0, alpha * fade * fade));
        }
    }
}
