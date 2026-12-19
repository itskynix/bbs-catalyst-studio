package mchorse.bbs_mod.ui.framework.tooltips.styles;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.MinecraftTheme;
import mchorse.bbs_mod.ui.framework.elements.windows.NostalgiaTheme;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.colors.Colors;

public class LightTooltipStyle extends TooltipStyle
{
    @Override
    public void renderBackground(UIContext context, Area area)
    {
        if (ClassicTheme.on())
        {
            ClassicTheme.tooltip(context.batcher, area.x, area.y, area.ex(), area.ey());

            return;
        }

        if (NostalgiaTheme.on())
        {
            NostalgiaTheme.menu(context.batcher, area.x, area.y, area.ex(), area.ey());

            return;
        }

        if (MinecraftTheme.on())
        {
            MinecraftTheme.tooltip(context.batcher, area.x, area.y, area.ex(), area.ey());

            return;
        }

        context.batcher.dropShadow(area.x, area.y, area.ex(), area.ey(), 4, Colors.A50, 0);
        area.render(context.batcher, Colors.WHITE);
    }

    @Override
    public int getTextColor()
    {
        if (ClassicTheme.on())
        {
            return Colors.WHITE;
        }

        if (NostalgiaTheme.on())
        {
            return 0xff1c1c1c;
        }

        if (MinecraftTheme.on())
        {
            return Colors.WHITE;
        }

        return 0;
    }

    @Override
    public int getForegroundColor()
    {
        if (ClassicTheme.on())
        {
            return Colors.WHITE;
        }

        if (NostalgiaTheme.on())
        {
            return 0xff1c1c1c;
        }

        if (MinecraftTheme.on())
        {
            return Colors.WHITE;
        }

        return 0;
    }
}