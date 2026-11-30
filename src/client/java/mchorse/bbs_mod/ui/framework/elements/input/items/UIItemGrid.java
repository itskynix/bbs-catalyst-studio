package mchorse.bbs_mod.ui.framework.elements.input.items;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.tooltips.TooltipPlacement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.GridLayout;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.ui.utils.cells.CellState;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

public abstract class UIItemGrid<T> extends UIItems<T>
{
    public static final int GHOST_SIZE = 48;

    private static final int CAPTION_OFFSET = 8;

    private static final Area CAPTION_CARD = new Area();

    protected final GridLayout layout;
    protected final CellState state = new CellState();

    private int cellSize = 60;
    private boolean embedded;
    private boolean horizontal;
    private int lastHeight = -1;

    protected int hoverIndex = -1;

    private String hoverCaption;

    public UIItemGrid(Consumer<List<T>> callback, GridLayout layout)
    {
        this(callback, null, layout);
    }

    public UIItemGrid(Consumer<List<T>> callback, BiPredicate<T, T> same, GridLayout layout)
    {
        this(callback, same, null, null, layout);
    }

    public UIItemGrid(Consumer<List<T>> callback, BiPredicate<T, T> same, Selection<T> selection, ItemDrag<T> drag, GridLayout layout)
    {
        super(callback, same, selection, drag);

        this.layout = layout;
        this.scroll.scrollSpeed = 40;

        this.tooltip(IKey.EMPTY);
    }

    public UIItemGrid<T> embedded()
    {
        this.embedded = true;
        this.scroll.scrollbar = false;

        return this;
    }

    public UIItemGrid<T> horizontal()
    {
        this.horizontal = true;
        this.layout.strip();
        this.scroll.direction = ScrollDirection.HORIZONTAL;

        return this;
    }

    public boolean isHorizontal()
    {
        return this.horizontal;
    }

    public GridLayout getLayout()
    {
        return this.layout;
    }

    public int getCellSize()
    {
        return this.cellSize;
    }

    public void setCellSize(int size)
    {
        this.cellSize = Math.max(1, size);
        this.relayout();
    }

    protected abstract void renderCell(UIContext context, T item, int x, int y, int w, int h, CellState state);

    protected String caption(T item)
    {
        return null;
    }

    protected Object dropTargetAt(int x, int y)
    {
        return null;
    }

    protected boolean isExpanded()
    {
        return true;
    }

    protected boolean showsCaption(UIContext context, T item, int cellWidth)
    {
        return true;
    }

    public void relayout()
    {
        int width = Math.max(this.cellSize, this.area.w);

        this.layout.set(width, this.cellSize, this.visible().size());

        int h = this.contentSize();

        if (this.embedded)
        {
            this.syncHeight(h);
        }
        else
        {
            this.scroll.scrollSize = h;
            this.scroll.clamp();
        }
    }

    private void syncHeight(int h)
    {
        if (this.lastHeight == h)
        {
            return;
        }

        this.lastHeight = h;
        this.h(h);

        UIElement container = this.getParentContainer();

        if (container != null)
        {
            container.invalidateLayout();
        }
    }

    @Override
    public void resize()
    {
        super.resize();

        this.relayout();
    }

    @Override
    protected boolean hasOwnScroll()
    {
        return !this.embedded;
    }

    @Override
    protected int originX()
    {
        return this.horizontal ? this.area.x - (int) this.scroll.getScroll() : super.originX();
    }

    @Override
    protected int originY()
    {
        return this.embedded || this.horizontal ? this.area.y : super.originY();
    }

    @Override
    protected boolean clearsOnEmpty()
    {
        return true;
    }

    @Override
    protected int indexAt(int x, int y)
    {
        if (!this.isExpanded())
        {
            return -1;
        }

        int index = this.layout.getIndex(x, y);

        return index < this.visible().size() ? index : -1;
    }

    @Override
    protected void areaOf(int index, Area out)
    {
        out.set(this.layout.getX(index), this.layout.getY(index), this.layout.getCellWidth(), this.layout.getCellHeight());
    }

    @Override
    protected int insertionAt(int x, int y)
    {
        return this.isExpanded() ? this.layout.getInsertion(x, y) : this.visible().size();
    }

    @Override
    protected int contentSize()
    {
        return this.horizontal ? this.layout.getContentWidth() : this.layout.getContentHeight(this.isExpanded());
    }

    @Override
    protected int step(int index, int dx, int dy)
    {
        int size = this.visible().size();

        if (dx != 0)
        {
            return MathUtils.clamp(index + dx, 0, size - 1);
        }

        int target = index + dy * this.layout.getPerRow();

        return target < 0 || target >= size ? index : target;
    }

    @Override
    protected void scrollIntoView(int index)
    {
        if (!this.embedded && index >= 0 && index < this.layout.getCount())
        {
            if (this.horizontal)
            {
                this.scroll.scrollIntoView(this.layout.getX(index), this.layout.getCellWidth() + this.layout.getGap(), this.layout.getGap());
            }
            else
            {
                this.scroll.scrollIntoView(this.layout.getY(index), this.layout.getCellHeight() + this.layout.getGap(), this.layout.getGap());
            }
        }
    }

    @Override
    protected boolean pressItem(int index, UIContext context)
    {
        return super.pressItem(index, context);
    }

    @Override
    protected void reportDropTarget(int x, int y)
    {
        Object target = this.dropTargetAt(x, y);

        if (target != null)
        {
            this.drag.setTarget(target);
        }
        else
        {
            super.reportDropTarget(x, y);
        }
    }

    protected void updateHover(UIContext context)
    {
        boolean inside = this.area.isInside(context) && !this.drag.isActive() && !context.hasContextMenu();
        int x = this.contentX(context);
        int y = this.contentY(context);

        this.hoverIndex = inside ? this.indexAt(x, y) : -1;
        this.hoverCaption = null;

        if (this.hoverIndex == -1)
        {
            return;
        }

        T item = this.visible().get(this.hoverIndex);
        int width = this.layout.getCellWidth();

        if (!this.marquee.isActive() && !this.showsCaption(context, item, width))
        {
            this.hoverCaption = this.caption(item);
        }
    }

    @Override
    public void render(UIContext context)
    {
        this.relayout();

        super.render(context);
    }

    @Override
    public void renderTooltip(UIContext context, Area area)
    {
        if (this.hoverCaption == null)
        {
            return;
        }

        FontRenderer font = context.batcher.getFont();
        Area card = TooltipPlacement.nearMouse(context, font.getWidth(this.hoverCaption) + 6, font.getHeight() + 6, CAPTION_OFFSET, true, 2, CAPTION_CARD);

        context.batcher.textCard(this.hoverCaption, card.x + 3, card.y + 3, Colors.WHITE, Colors.A75, 3);
    }

    @Override
    protected void renderContent(UIContext context)
    {
        this.updateHover(context);

        if (this.isExpanded())
        {
            this.renderCells(context);
        }
    }

    protected Area visibleWindow()
    {
        if (this.embedded)
        {
            UIElement container = this.getParentContainer();

            return container == null ? null : container.area;
        }

        return this.area;
    }

    protected void renderCells(UIContext context)
    {
        List<T> visible = this.visible();
        Area window = this.visibleWindow();
        int cellW = this.layout.getCellWidth();
        int cellH = this.layout.getCellHeight();
        int ox = this.originX();
        int oy = this.originY();

        for (int i = 0; i < visible.size(); i++)
        {
            int cx = ox + this.layout.getX(i);
            int cy = oy + this.layout.getY(i);

            if (window != null && (this.horizontal
                ? cx + cellW < window.x || cx > window.ex()
                : cy + cellH < window.y || cy > window.ey()))
            {
                continue;
            }

            T item = visible.get(i);

            this.state.reset();
            this.state.hover = i == this.hoverIndex;
            this.state.picked = this.selection.contains(item);
            this.state.selected = this.state.picked && !this.selection.isGroup();
            this.state.dragged = this.drag.isDragging(item);
            this.state.dropTarget = this.drag.isTarget(item);

            this.renderCell(context, item, cx, cy, cellW, cellH, this.state);
        }
    }

    @Override
    protected void renderInsertion(UIContext context, int insertion)
    {
        int count = this.visible().size();
        int primary = BBSSettings.primaryColor.get();

        if (insertion < 0)
        {
            return;
        }

        if (!this.isExpanded() || count == 0)
        {
            context.batcher.outline(this.area.x, this.area.y, this.area.ex(), this.area.y + Math.max(2, this.layout.getHeader()), Colors.A100 | primary, 1);

            return;
        }

        int gap = this.layout.getGap();
        int x;
        int y;

        if (insertion < count)
        {
            x = this.layout.getX(insertion) - gap / 2 - 1;
            y = this.layout.getY(insertion);
        }
        else
        {
            x = this.layout.getX(count - 1) + this.layout.getCellWidth() + gap / 2 - 1;
            y = this.layout.getY(count - 1);
        }

        x += this.originX();
        y += this.originY();

        context.batcher.box(x, y, x + 2, y + this.layout.getCellHeight(), Colors.A100 | primary);
    }

    @Override
    protected void renderDragGhost(UIContext context)
    {
        if (this.embedded || this.drag.getItems().isEmpty())
        {
            return;
        }

        int size = Math.min(this.cellSize, GHOST_SIZE);
        int h = this.layout.heightFor(size);
        T front = this.drag.getItems().get(0);

        this.drag.renderGhost(context, size, h, this.drag.hasTarget(), (ctx, x, y, w, gh) ->
        {
            this.renderCell(ctx, front, x, y, w, gh, this.state.reset());
        });
    }
}
