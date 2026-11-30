package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.IntUnaryOperator;

public final class CacheBar
{
    private static final int HEIGHT = 3;

    private static final int MARK = 2;

    private CacheBar()
    {}

    public static void render(UIContext context, Area area, SceneStatus status, IntUnaryOperator toX)
    {
        int y2 = area.ey();
        int y1 = y2 - HEIGHT;

        int x0 = toX.applyAsInt(0);
        int x1 = toX.applyAsInt(status.end());
        int left = Math.max(area.x, Math.min(x0, x1));
        int right = Math.min(area.ex(), Math.max(x0, x1));

        if (right <= left)
        {
            return;
        }

        context.batcher.box(left, y1, right, y2, Colors.A50 | Colors.GRAY);

        int filled = Math.min(right, Math.max(left, toX.applyAsInt(status.computed() + 1)));

        if (status.waiting())
        {
            context.batcher.box(left, y1, right, y2, Colors.A75 | Colors.ORANGE);
        }
        else if (filled > left)
        {
            context.batcher.box(left, y1, filled, y2, Colors.A100 | Colors.CYAN);
        }

        if (status.computing() && filled > left && filled < right)
        {
            context.batcher.box(filled - MARK, y1, filled, y2, Colors.WHITE);
        }

        if (status.full())
        {
            notch(context, area, y1, y2, filled);
        }

        if (status.lostAt() >= 0)
        {
            notch(context, area, y1, y2, toX.applyAsInt(status.lostAt()));
        }
    }

    private static void notch(UIContext context, Area area, int y1, int y2, int x)
    {
        int a = Math.max(area.x, x - MARK);
        int b = Math.min(area.ex(), x + MARK);

        if (b > a)
        {
            context.batcher.box(a, y1 - 1, b, y2, Colors.A100 | Colors.RED);
        }
    }
}
