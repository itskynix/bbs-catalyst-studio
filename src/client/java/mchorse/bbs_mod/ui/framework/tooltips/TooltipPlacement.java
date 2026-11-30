package mchorse.bbs_mod.ui.framework.tooltips;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.MathUtils;

public class TooltipPlacement
{
    public static Area place(UIContext context, Area anchor, int w, int h, Direction direction, int gap, int padding, Area target)
    {
        placeAt(context, anchor, w, h, direction, gap, padding, target);

        if (target.intersects(anchor))
        {
            placeAt(context, anchor, w, h, direction.opposite(), gap, padding, target);
        }

        return target;
    }

    private static void placeAt(UIContext context, Area anchor, int w, int h, Direction direction, int gap, int padding, Area target)
    {
        int x = anchor.x(direction.anchorX) - (int) (w * (1 - direction.anchorX)) + gap * direction.factorX;
        int y = anchor.y(direction.anchorY) - (int) (h * (1 - direction.anchorY)) + gap * direction.factorY;

        target.set(clampX(context, x, w, padding), clampY(context, y, h, padding), w, h);
    }

    public static Area nearMouse(UIContext context, int w, int h, int offset, boolean below, int padding, Area target)
    {
        int x = context.mouseX + offset;
        int y = below ? context.mouseY + offset : context.mouseY - offset - h;

        if (x + w > context.menu.width - padding)
        {
            x = context.mouseX - offset - w;
        }

        if (below ? y + h > context.menu.height - padding : y < padding)
        {
            y = below ? context.mouseY - offset - h : context.mouseY + offset;
        }

        target.set(clampX(context, x, w, padding), clampY(context, y, h, padding), w, h);

        return target;
    }

    private static int clampX(UIContext context, int x, int w, int padding)
    {
        return MathUtils.clamp(x, padding, context.menu.width - w - padding);
    }

    private static int clampY(UIContext context, int y, int h, int padding)
    {
        return MathUtils.clamp(y, padding, context.menu.height - h - padding);
    }
}
