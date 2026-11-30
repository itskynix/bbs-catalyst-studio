package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UIScrollView;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

public class UITabStrip extends UIScrollView
{
    private final List<UIElement> tabs = new ArrayList<>();

    private IntSupplier active = () -> -1;
    private IntSupplier activeColor = () -> Colors.A75 | BBSSettings.primaryColor.get();
    private Direction activeEdge = Direction.BOTTOM;
    private IntSupplier background;
    private IntFunction<IKey> hoverLabels;
    private boolean fixed;

    private IntConsumer onSelect;
    private IntConsumer onClose;
    private BiConsumer<Integer, Integer> onReorder;

    public UITabStrip(ScrollDirection direction)
    {
        super(direction);

        this.scroll.noScrollbar();
        this.direction(direction);
    }

    public UITabStrip direction(ScrollDirection direction)
    {
        this.scroll.direction = direction;

        if (direction == ScrollDirection.VERTICAL)
        {
            this.column(0).scroll().vertical();
        }
        else
        {
            this.row(0).scroll();
        }

        return this;
    }

    public UITabStrip active(IntSupplier active)
    {
        this.active = active;

        return this;
    }

    public UITabStrip activeColor(IntSupplier color)
    {
        this.activeColor = color;
        this.activeEdge = null;

        return this;
    }

    public UITabStrip activeEdge(Direction edge)
    {
        this.activeEdge = edge;

        return this;
    }

    public UITabStrip background(IntSupplier color)
    {
        this.background = color;

        return this;
    }

    public UITabStrip hoverLabels(IntFunction<IKey> labels)
    {
        this.hoverLabels = labels;

        return this;
    }

    public UITabStrip fixed()
    {
        this.fixed = true;

        return this;
    }

    public UITabStrip onSelect(IntConsumer callback)
    {
        this.onSelect = callback;

        return this;
    }

    public UITabStrip onClose(IntConsumer callback)
    {
        this.onClose = callback;

        return this;
    }

    public UITabStrip onReorder(BiConsumer<Integer, Integer> callback)
    {
        this.onReorder = callback;

        return this;
    }

    public <T extends UIElement> T addTab(T tab)
    {
        this.tabs.add(tab);
        this.add(tab);

        return tab;
    }

    public UIElement getTab(int index)
    {
        return index >= 0 && index < this.tabs.size() ? this.tabs.get(index) : null;
    }

    public int getTabCount()
    {
        return this.tabs.size();
    }

    public int indexOf(UIElement tab)
    {
        return this.tabs.indexOf(tab);
    }

    @Override
    public void removeAll()
    {
        super.removeAll();

        this.tabs.clear();
    }

    public int getTabIndex(int mouseX, int mouseY)
    {
        if (!this.area.isInside(mouseX, mouseY))
        {
            return -1;
        }

        boolean vertical = this.scroll.direction == ScrollDirection.VERTICAL;
        int shift = (int) this.scroll.getScroll();
        int x = mouseX + (vertical ? 0 : shift);
        int y = mouseY + (vertical ? shift : 0);

        for (int i = 0; i < this.tabs.size(); i++)
        {
            if (this.tabs.get(i).area.isInside(x, y))
            {
                return i;
            }
        }

        return -1;
    }

    public void select(int index)
    {
        if (this.onSelect != null && index >= 0 && index < this.tabs.size())
        {
            this.onSelect.accept(index);
        }
    }

    public void select(UIElement tab)
    {
        this.select(this.tabs.indexOf(tab));
    }

    public void close(int index)
    {
        if (this.onClose != null && index >= 0 && index < this.tabs.size())
        {
            this.onClose.accept(index);
        }
    }

    public void reorder(int from, int to)
    {
        if (this.onReorder != null && from != to && this.getTab(from) != null && this.getTab(to) != null)
        {
            this.onReorder.accept(from, to);
        }
    }

    protected boolean pressTab(int index, UIContext context)
    {
        return false;
    }

    @Override
    protected IUIElement childrenMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            int index = this.getTabIndex(context.mouseX, context.mouseY);

            if (index >= 0 && this.pressTab(index, context))
            {
                return this;
            }
        }

        return super.childrenMouseClicked(context);
    }

    @Override
    public void resize()
    {
        super.resize();

        if (this.fixed)
        {
            this.scroll.scrollSize = 0;
            this.scroll.clamp();
        }
    }

    public void renderInsertionCaret(UIContext context, int index)
    {
        UIElement tab = this.getTab(index);

        if (tab == null)
        {
            return;
        }

        int shift = (int) this.scroll.getScroll();
        int color = BBSSettings.primaryColor(Colors.A100);

        if (this.scroll.direction == ScrollDirection.VERTICAL)
        {
            int y = Math.min(tab.area.ey() - shift, this.area.ey() - 1);

            context.batcher.box(this.area.x, y - 1, this.area.ex(), y + 1, color);
        }
        else
        {
            int x = Math.min(tab.area.ex() - shift, this.area.ex() - 1);

            context.batcher.box(x - 1, this.area.y, x + 1, this.area.ey(), color);
        }
    }

    @Override
    public void render(UIContext context)
    {
        if (this.background != null)
        {
            this.area.render(context.batcher, this.background.getAsInt());
        }

        super.render(context);

        this.renderHoverCard(context);
    }

    @Override
    protected void preRender(UIContext context)
    {
        UIElement tab = this.getTab(this.active.getAsInt());

        if (tab != null)
        {
            if (this.activeEdge != null)
            {
                context.batcher.highlight(tab.area, this.activeEdge);
            }
            else
            {
                tab.area.render(context.batcher, this.activeColor.getAsInt());
            }
        }

        super.preRender(context);
    }

    protected boolean canShowHoverCard()
    {
        return true;
    }

    private void renderHoverCard(UIContext context)
    {
        if (this.hoverLabels == null || !this.canShowHoverCard())
        {
            return;
        }

        int hovered = this.getTabIndex(context.mouseX, context.mouseY);

        if (hovered < 0)
        {
            return;
        }

        String label = this.hoverLabels.apply(hovered).get();

        if (!label.isEmpty())
        {
            int ty = this.area.y - 14;

            context.batcher.textCard(label, context.mouseX + 6, ty < 2 ? this.area.ey() + 4 : ty);
        }
    }
}
