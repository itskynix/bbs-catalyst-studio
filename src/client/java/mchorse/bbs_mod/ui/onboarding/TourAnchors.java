package mchorse.bbs_mod.ui.onboarding;

import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public class TourAnchors
{
    private static final Map<String, Supplier<UIElement>[]> anchors = new HashMap<>();

    @SafeVarargs
    public static void register(String id, Supplier<UIElement>... elements)
    {
        anchors.put(id, elements);
    }

    public static Area resolve(String id)
    {
        Supplier<UIElement>[] suppliers = anchors.get(id);

        if (suppliers == null)
        {
            return null;
        }

        Area union = null;

        for (Supplier<UIElement> supplier : suppliers)
        {
            UIElement element = supplier.get();

            if (element == null || !element.canBeSeen() || element.area.w <= 0 || element.area.h <= 0)
            {
                continue;
            }

            Area area = element.area;

            if (union == null)
            {
                union = new Area(area);
            }
            else
            {
                union.setPoints(
                    Math.min(union.x, area.x), Math.min(union.y, area.y),
                    Math.max(union.ex(), area.ex()), Math.max(union.ey(), area.ey())
                );
            }
        }

        return union;
    }
}
