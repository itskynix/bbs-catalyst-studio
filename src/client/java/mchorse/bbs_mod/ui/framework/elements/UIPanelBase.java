package mchorse.bbs_mod.ui.framework.elements;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.utils.UIRenderable;
import mchorse.bbs_mod.ui.framework.elements.utils.UITabStrip;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.resizers.Flex;
import mchorse.bbs_mod.utils.Direction;

import java.util.ArrayList;
import java.util.List;

public class UIPanelBase <T extends UIElement> extends UIElement
{
    public T view;
    public UITabStrip buttons;
    public List<T> panels = new ArrayList<>();
    public Direction direction;

    private mchorse.bbs_mod.ui.framework.elements.overlay.SlideState viewSlide;

    public UIPanelBase()
    {
        this(Direction.BOTTOM);
    }

    public UIPanelBase(Direction direction)
    {
        super();

        this.direction = direction == null ? Direction.BOTTOM : direction;
        this.buttons = new UITabStrip(ScrollDirection.HORIZONTAL);
        this.buttons.scroll.cancelScrolling();
        this.buttons.scroll.scrollSpeed = 5;
        this.buttons.active(() -> this.panels.indexOf(this.view));
        this.buttons.onSelect((index) -> this.setPanel(this.panels.get(index)));

        this.setButtonsPlacement();

        this.add(new UIRenderable(this::renderOverlay), this.buttons);
    }

    private boolean isSideBar()
    {
        return this.direction.isHorizontal();
    }

    private boolean isFarBar()
    {
        return this.direction == Direction.BOTTOM || this.direction == Direction.RIGHT;
    }

    private void setButtonsPlacement()
    {
        boolean side = this.isSideBar();
        boolean far = this.isFarBar();

        this.buttons.resetFlex().relative(this);
        this.buttons.direction(side ? ScrollDirection.VERTICAL : ScrollDirection.HORIZONTAL);
        this.buttons.activeEdge(this.direction.opposite());

        if (side)
        {
            this.buttons.w(20).h(1F);

            if (far)
            {
                this.buttons.x(1F, -20);
            }
        }
        else
        {
            this.buttons.w(1F).h(20);

            if (far)
            {
                this.buttons.y(1F, -20);
            }
        }
    }

    private void setPanelPlacement(UIElement panel)
    {
        Flex flex = panel.getFlex();

        flex.relative = null;

        flex.x.reset();
        flex.y.reset();
        flex.w.reset();
        flex.h.reset();

        boolean side = this.isSideBar();
        boolean far = this.isFarBar();

        panel.relative(this).w(1F, side ? -20 : 0).h(1F, side ? 0 : -20);

        if (!far)
        {
            if (side)
            {
                panel.x(20);
            }
            else
            {
                panel.y(20);
            }
        }
    }

    public UIIcon registerPanel(T panel, IKey tooltip, Icon icon)
    {
        UIIcon button = new UIIcon(icon, (b) -> this.buttons.select(b));

        if (tooltip != null && !tooltip.get().isEmpty())
        {
            button.tooltip(tooltip, this.direction.opposite());
        }

        panel.markContainer();
        this.panels.add(panel);
        this.buttons.addTab(button);

        return button;
    }

    public void setPanel(T panel)
    {
        boolean change = this.view != null && panel != null && this.view != panel;

        this.viewSlide = change && mchorse.bbs_mod.ui.framework.elements.overlay.OverlayAnimation.isEnabled()
            ? mchorse.bbs_mod.ui.framework.elements.overlay.SlideState.opening()
            : null;

        if (this.view != null)
        {
            this.view.removeFromParent();
        }

        this.view = panel;

        if (this.view != null)
        {
            this.setPanelPlacement(panel);

            this.view.resize();
            this.prepend(this.view);
        }
    }

    public int viewShift(UIElement view)
    {
        if (this.viewSlide == null || view != this.view)
        {
            return 0;
        }

        boolean done = this.viewSlide.update();
        int shift = (int) Math.round((1D - this.viewSlide.shown()) * view.area.w);

        if (done)
        {
            this.viewSlide = null;

            return 0;
        }

        return shift;
    }

    protected void renderOverlay(UIContext context)
    {
        boolean side = this.isSideBar();
        boolean far = this.isFarBar();
        int x = side && far ? this.area.ex() - 20 : this.area.x;
        int y = !side && far ? this.area.ey() - 20 : this.area.y;

        this.renderBackground(context, x, y, side ? 20 : this.area.w, side ? this.area.h : 20);
    }

    protected void renderBackground(UIContext context, int x, int y, int w, int h)
    {}
}