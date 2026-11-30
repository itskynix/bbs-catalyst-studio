package mchorse.bbs_mod.ui.dashboard.panels.bar;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.tooltips.LabelTooltip;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class UIPanelActionBar extends UIElement
{
    public static final int BUTTON_SIZE = UIPanelTopBar.HEIGHT;
    public static final int SEPARATOR_WIDTH = 8;

    private static final Direction EDGE = Direction.BOTTOM;

    private final List<UIIcon> editors = new ArrayList<>();
    private final List<UIIcon> actions = new ArrayList<>();
    private final List<UIIcon> layout = new ArrayList<>();
    private final List<UIIcon> common = new ArrayList<>();
    private final UIElement editorSeparator = new UIElement();
    private final UIElement separator = new UIElement();

    private UIIcon menu;
    private int contentWidth;

    public UIPanelActionBar()
    {
        this.editorSeparator.wh(SEPARATOR_WIDTH, BUTTON_SIZE);
        this.separator.wh(SEPARATOR_WIDTH, BUTTON_SIZE);

        this.row(0);
        this.sync();
    }

    public UIPanelActionBar editor(UIIcon icon, BooleanSupplier active)
    {
        this.editors.add(this.adopt(icon, active));
        this.sync();

        return this;
    }

    public UIPanelActionBar action(UIIcon icon)
    {
        return this.action(icon, null);
    }

    public UIPanelActionBar action(UIIcon icon, BooleanSupplier active)
    {
        this.actions.add(this.adopt(icon, active));
        this.sync();

        return this;
    }

    public UIPanelActionBar layout(UIIcon icon, BooleanSupplier active)
    {
        this.layout.add(this.adopt(icon, active));
        this.sync();

        return this;
    }

    public UIPanelActionBar common(UIIcon icon)
    {
        this.common.add(this.adopt(icon, null));
        this.sync();

        return this;
    }

    public UIPanelActionBar menu(UIIcon icon)
    {
        this.menu = this.adopt(icon, null);
        this.sync();

        return this;
    }

    private UIIcon adopt(UIIcon icon, BooleanSupplier active)
    {
        icon.wh(BUTTON_SIZE, BUTTON_SIZE);

        if (active != null)
        {
            icon.highlight(active, EDGE);
        }

        if (icon.tooltip instanceof LabelTooltip label)
        {
            label.direction = EDGE;
        }

        return icon;
    }

    public void sync()
    {
        this.removeAll();

        int width = this.addSlot(this.editors, 0);

        if (width > 0 && this.hasVisible(this.actions))
        {
            this.add(this.editorSeparator);

            width += SEPARATOR_WIDTH;
        }

        width = this.addSlot(this.actions, width);

        if (width > 0 && (this.hasVisible(this.layout) || this.hasVisible(this.common) || this.isVisible(this.menu)))
        {
            this.add(this.separator);

            width += SEPARATOR_WIDTH;
        }

        width = this.addSlot(this.layout, width);
        width = this.addSlot(this.common, width);

        if (this.isVisible(this.menu))
        {
            this.add(this.menu);

            width += BUTTON_SIZE;
        }

        this.contentWidth = width;
        this.setVisible(width > 0);
    }

    private int addSlot(List<UIIcon> slot, int width)
    {
        for (UIIcon icon : slot)
        {
            if (icon.isVisible())
            {
                this.add(icon);

                width += BUTTON_SIZE;
            }
        }

        return width;
    }

    private boolean hasVisible(List<UIIcon> slot)
    {
        for (UIIcon icon : slot)
        {
            if (icon.isVisible())
            {
                return true;
            }
        }

        return false;
    }

    private boolean isVisible(UIIcon icon)
    {
        return icon != null && icon.isVisible();
    }

    public void attachTo(UIElement parent)
    {
        this.removeFromParent();
        this.relative(parent).x(1F).y(0).h(UIPanelTopBar.HEIGHT).anchorX(1F);
        this.w(this.getContentWidth());

        parent.add(this);
    }

    public int getContentWidth()
    {
        return this.isVisible() ? this.contentWidth : 0;
    }

    @Override
    public void render(UIContext context)
    {
        this.renderHover(context, this.editors);
        this.renderHover(context, this.actions);
        this.renderHover(context, this.layout);
        this.renderHover(context, this.common);

        if (this.menu != null)
        {
            this.renderHover(context, this.menu);
        }

        this.renderSeparator(context, this.editorSeparator);
        this.renderSeparator(context, this.separator);

        super.render(context);
    }

    private void renderSeparator(UIContext context, UIElement separator)
    {
        if (separator.getParent() != this)
        {
            return;
        }

        Area area = separator.area;
        int x = area.mx();

        context.batcher.box(x, area.y + 3, x + 1, area.ey() - 3, BBSSettings.dividerColor());
    }

    private void renderHover(UIContext context, List<UIIcon> slot)
    {
        for (UIIcon icon : slot)
        {
            this.renderHover(context, icon);
        }
    }

    private void renderHover(UIContext context, UIIcon icon)
    {
        Area area = icon.area;

        if (icon.isVisible() && !icon.isHighlighted() && area.isInside(context.mouseX, context.mouseY))
        {
            context.batcher.box(area.x, area.y, area.ex(), area.ey(), BBSSettings.color(BBSSettings.raisedSurface(), Colors.A25));
        }
    }
}
