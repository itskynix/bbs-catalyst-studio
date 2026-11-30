package mchorse.bbs_mod.ui.utils;

import java.util.function.Function;
import java.util.function.IntFunction;

public class ScrollZoomAnchor
{
    public record Placement(int top, int height)
    {}

    public static <T> void keep(Scroll scroll, int mouseY, IntFunction<T> itemAt, Function<T, Placement> placement, Runnable relayout)
    {
        int contentY = mouseY + (int) scroll.getScroll();
        T item = itemAt.apply(contentY);
        float within = 0F;

        if (item != null)
        {
            Placement before = placement.apply(item);

            within = before.height() > 0 ? (contentY - before.top()) / (float) before.height() : 0F;
        }

        relayout.run();

        if (item != null)
        {
            Placement after = placement.apply(item);

            scroll.setScroll(after.top() + within * after.height() - mouseY);
        }
    }
}
