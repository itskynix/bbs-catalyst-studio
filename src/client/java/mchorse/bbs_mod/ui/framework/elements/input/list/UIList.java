package mchorse.bbs_mod.ui.framework.elements.input.list;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.input.items.UIItems;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.ui.utils.renderers.EmptyStateRenderer;
import mchorse.bbs_mod.ui.utils.keys.KeyCodes;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.IntSupplier;

public abstract class UIList <T> extends UIItems<T>
{
    public static final int ROW_PADDING = 4;

    public static final int ARROW_SLOT = 10;

    public static final int ICON_SLOT = 16;
    public static final int ICON_GAP = 3;

    public static int iconRowTextX(int contentX)
    {
        return contentX + ARROW_SLOT + ICON_SLOT + ICON_GAP;
    }

    private static final int GUIDE_COLOR = Colors.A25 | 0xFFFFFF;

    private static final int ROW_MIN_HEIGHT = 10;

    private static final float ROW_SCALE_MIN = 0.6F;
    private static final float ROW_SCALE_MAX = 3F;
    private static final float ROW_SCALE_STEP = 0.1F;

    private static float rowScale = 1F;

    public static void setRowScale(float scale)
    {
        rowScale = MathUtils.clamp(scale, ROW_SCALE_MIN, ROW_SCALE_MAX);
    }

    public static float getRowScale()
    {
        return rowScale;
    }

    protected List<T> list = new ArrayList<>();

    private List<T> copy = new ArrayList<>();

    public List<Integer> current = new CurrentIndices();

    private String filter = "";

    private int baseRowHeight;

    public int rowHeight()
    {
        return this.scroll.scrollItemSize;
    }

    private int pendingNarrow = -1;
    private List<Pair<T, Integer>> filtered = new ArrayList<>();

    private List<T> filteredItems = new ArrayList<>();

    private IKey emptyLabel;

    private IntSupplier emptyBackground = BBSSettings::chromeSurface;

    public UIList(Consumer<List<T>> callback)
    {
        super(callback, (a, b) -> a == b);
    }

    public UIList(Consumer<List<T>> callback, BiPredicate<T, T> same)
    {
        super(callback, same);
    }

    public UIList<T> emptyState(IKey label)
    {
        this.emptyLabel = label;

        return this;
    }

    public UIList<T> emptyState(IKey label, IntSupplier background)
    {
        this.emptyBackground = background;

        return this.emptyState(label);
    }

    @Override
    public UIList<T> background()
    {
        return this.background(Colors.A50);
    }

    @Override
    public UIList<T> background(int color)
    {
        this.background = color;

        return this;
    }

    @Override
    public UIList<T> multi()
    {
        this.multi = true;

        return this;
    }

    @Override
    public UIList<T> sorting()
    {
        this.sorting = true;

        return this;
    }

    @Override
    public UIList<T> cancelScrollEdge()
    {
        this.scroll.cancelScrollEdge = true;

        return this;
    }

    protected int rowColor(T element)
    {
        return 0;
    }

    protected boolean isHeader(T element)
    {
        return false;
    }

    protected boolean canScaleRows()
    {
        return true;
    }

    protected int indent(T element)
    {
        return 0;
    }

    protected Boolean branch(T element)
    {
        return null;
    }

    protected void toggle(T element)
    {}

    protected int rowContentX(T element)
    {
        return ROW_PADDING + this.indent(element);
    }

    protected boolean hitsArrow(T element, int contentX)
    {
        return this.branch(element) != null && contentX < this.rowContentX(element) + ARROW_SLOT;
    }

    protected int indentStep()
    {
        return 0;
    }

    protected void renderTreeGuides(UIContext context, int x, int y, int depth, int lines, boolean last, int textX)
    {
        if (depth <= 0)
        {
            return;
        }

        int h = this.scroll.scrollItemSize;
        int mid = y + h / 2;

        for (int level = 0; level < depth - 1; level++)
        {
            if ((lines & (1 << level)) != 0)
            {
                int lx = this.guideX(x, level);

                context.batcher.box(lx, y, lx + 1, y + h, GUIDE_COLOR);
            }
        }

        int lx = this.guideX(x, depth - 1);

        context.batcher.box(lx, y, lx + 1, last ? mid + 1 : y + h, GUIDE_COLOR);
        context.batcher.box(lx + 1, mid, textX - 2, mid + 1, GUIDE_COLOR);
    }

    protected int guideX(int x, int level)
    {
        return x + ROW_PADDING + level * this.indentStep() + 2;
    }

    public static int childGuideLines(int lines, int depth, boolean last)
    {
        return !last && depth > 0 ? lines | (1 << (depth - 1)) : lines;
    }

    protected void renderArrow(UIContext context, T element, int x, int y, boolean lit)
    {
        Boolean expanded = this.branch(element);

        if (expanded != null)
        {
            UISection.renderArrow(context, x + this.rowContentX(element) + ARROW_SLOT / 2, y + this.scroll.scrollItemSize / 2, expanded, RowStyle.iconColor(lit));
        }
    }

    public static final float DROP_EDGE = 0.25F;

    protected boolean acceptsDrop(T element)
    {
        return false;
    }

    protected int dropInset(T element)
    {
        return this.rowContentX(element);
    }

    @Override
    protected int insertionInset(int insertion)
    {
        List<T> visible = this.visible();
        int inset = 0;

        if (insertion > 0 && insertion - 1 < visible.size())
        {
            inset = this.dropInset(visible.get(insertion - 1));
        }

        if (insertion >= 0 && insertion < visible.size())
        {
            inset = Math.max(inset, this.dropInset(visible.get(insertion)));
        }

        return inset;
    }

    @Override
    protected void reportDropTarget(int x, int y)
    {
        int index = this.indexAt(x, y);

        if (index != -1)
        {
            T row = this.visible().get(index);
            int size = this.scroll.scrollItemSize;
            int within = y - index * size;

            if (within > size * DROP_EDGE && within < size * (1F - DROP_EDGE)
                && this.acceptsDrop(row) && !this.drag.isDragging(row))
            {
                this.drag.setTarget(row);

                return;
            }
        }

        super.reportDropTarget(x, y);
    }

    public void filter(String filter)
    {
        filter = filter.toLowerCase();

        if (this.filter.equals(filter))
        {
            return;
        }

        this.filter = filter;
        this.refilter();
    }

    protected void refilter()
    {
        String filter = this.filter;

        this.filtered.clear();
        this.filteredItems.clear();

        if (filter.isEmpty())
        {
            this.update();

            return;
        }

        String qwerty = KeyCodes.cyrillicToQwerty(filter);

        for (int i = 0; i < this.list.size(); i ++)
        {
            T element = this.list.get(i);
            String target = this.elementToString(this.getContext(), i, element).toLowerCase();

            if (target.contains(filter) || target.contains(qwerty))
            {
                this.filtered.add(new Pair<>(element, i));
                this.filteredItems.add(element);
            }
        }

        this.update();
        this.scroll.updateTarget();
    }

    public boolean isFiltering()
    {
        return !this.filter.isEmpty();
    }

    protected T getElementAt(int visibleIndex)
    {
        if (visibleIndex < 0)
        {
            return null;
        }

        if (!this.isFiltering())
        {
            return this.exists(visibleIndex) ? this.list.get(visibleIndex) : null;
        }

        return this.exists(this.filtered, visibleIndex) ? this.filtered.get(visibleIndex).a : null;
    }

    @Override
    protected List<T> visible()
    {
        return this.isFiltering() ? this.filteredItems : this.list;
    }

    @Override
    protected int indexAt(int x, int y)
    {
        if (y < 0)
        {
            return -1;
        }

        int index = y / this.scroll.scrollItemSize;

        return index < this.visible().size() ? index : -1;
    }

    @Override
    protected void areaOf(int index, Area out)
    {
        int s = this.scroll.scrollItemSize;

        out.set(0, index * s, this.area.w, s);
    }

    @Override
    protected int insertionAt(int x, int y)
    {
        int s = this.scroll.scrollItemSize;

        return MathUtils.clamp((y + s / 2) / s, 0, this.visible().size());
    }

    @Override
    protected int contentSize()
    {
        return this.visible().size() * this.scroll.scrollItemSize;
    }

    @Override
    protected int step(int index, int dx, int dy)
    {
        if (dx != 0)
        {
            return -1;
        }

        return MathUtils.clamp(index + dy, 0, this.visible().size() - 1);
    }

    protected int indexOfItem(T item)
    {
        for (int i = 0; i < this.list.size(); i++)
        {
            if (this.list.get(i) == item)
            {
                return i;
            }
        }

        return -1;
    }

    public boolean isSelected()
    {
        return !this.isDeselected();
    }

    public boolean isDeselected()
    {
        if (this.current.isEmpty())
        {
            return true;
        }

        for (Integer index : this.current)
        {
            if (this.exists(index))
            {
                return false;
            }
        }

        return true;
    }

    public List<Integer> getCurrentIndices()
    {
        return this.current;
    }

    public List<T> getCurrent()
    {
        this.copy.clear();

        for (T item : this.selection.getItems())
        {
            if (this.indexOfItem(item) != -1)
            {
                this.copy.add(item);
            }
        }

        return this.copy;
    }

    @Override
    protected List<T> selected()
    {
        return this.getCurrent();
    }

    public T getCurrentFirst()
    {
        if (!this.current.isEmpty())
        {
            int index = this.current.get(0);

            if (this.exists(index))
            {
                return this.list.get(index);
            }
        }

        return null;
    }

    public int getIndex()
    {
        if (this.current.isEmpty())
        {
            return -1;
        }

        int index = this.current.get(0);

        return this.exists(index) ? index : -1;
    }

    public int getHoveredIndex(UIContext context)
    {
        if (!this.area.isInside(context))
        {
            return -1;
        }

        return (context.mouseY - this.area.y + (int) this.scroll.getScroll()) / this.scroll.scrollItemSize;
    }

    protected int getIndexAtCursor(UIContext context)
    {
        int row = this.getHoveredIndex(context);

        if (row < 0)
        {
            return -1;
        }

        if (this.isFiltering())
        {
            if (row >= this.filtered.size())
            {
                return -1;
            }

            return this.filtered.get(row).b;
        }

        return this.exists(row) ? row : -1;
    }

    public void deselect()
    {
        this.setIndex(-1);
    }

    public void setIndex(int index)
    {
        this.current.clear();
        this.addIndex(index);
    }

    public void addIndex(int index)
    {
        if (this.exists(index) && !this.current.contains(index))
        {
            this.current.add(index);
        }
    }

    public void toggleIndex(int index)
    {
        if (this.exists(index))
        {
            int i = this.current.indexOf(index);

            if (i == -1)
            {
                this.current.add(index);
            }
            else
            {
                this.current.remove(i);
            }
        }
    }

    public void setCurrent(T element)
    {
        this.current.clear();

        int index = this.list.indexOf(element);

        if (this.exists(index))
        {
            this.current.add(index);
        }
    }

    public void setCurrent(List<T> elements)
    {
        if (!this.multi && !elements.isEmpty())
        {
            this.setCurrent(elements.get(0));

            return;
        }

        this.current.clear();

        for (T element : elements)
        {
            int index = this.list.indexOf(element);

            if (this.exists(index))
            {
                this.current.add(index);
            }
        }
    }

    public void setCurrentScroll(T element)
    {
        this.setCurrent(element);

        if (!this.current.isEmpty())
        {
            this.scroll.setScroll(this.current.get(0) * this.scroll.scrollItemSize);
        }
    }

    public boolean pick(int index)
    {
        if (index < 0 || index >= this.list.size())
        {
            return false;
        }

        this.setIndex(index);
        this.fireCallback();

        return true;
    }

    @Override
    public void selectAll()
    {
        if (!this.multi)
        {
            return;
        }

        this.selection.setAll(this.list);
    }

    public List<T> getList()
    {
        return this.list;
    }

    public void clear()
    {
        this.filter("");

        this.current.clear();
        this.list.clear();
        this.update();
    }

    public void add(T element)
    {
        this.list.add(element);
        this.update();
    }

    public void add(Collection<T> elements)
    {
        this.list.addAll(elements);
        this.update();
    }

    public void replace(T element)
    {
        int index = this.current.size() == 1 ? this.current.get(0) : -1;

        if (this.exists(index))
        {
            this.list.set(index, element);

            this.selection.set(element, null);
        }
    }

    public void setList(List<T> list)
    {
        if (list == null)
        {
            return;
        }

        this.list = list;
        this.refilter();
        this.update();
    }

    public void remove(T element)
    {
        this.list.remove(element);
        this.update();
    }

    public final void sort()
    {
        this.sortElements();
    }

    protected boolean sortElements()
    {
        return false;
    }

    public void update()
    {
        this.scroll.setSize(this.visible().size());
        this.scroll.clamp();
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        if (this.canScaleRows() && Window.isAltPressed() && context.mouseWheel != 0D && this.area.isInside(context))
        {
            setRowScale(rowScale - (float) Math.signum(context.mouseWheel) * ROW_SCALE_STEP);

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public void render(UIContext context)
    {
        this.applyRowScale();

        super.render(context);
    }

    private void applyRowScale()
    {
        if (!this.canScaleRows())
        {
            return;
        }

        if (this.baseRowHeight == 0)
        {
            this.baseRowHeight = this.scroll.scrollItemSize;
        }

        int height = Math.max(ROW_MIN_HEIGHT, Math.round(this.baseRowHeight * rowScale));

        if (height != this.scroll.scrollItemSize)
        {
            this.scroll.scrollItemSize = height;
            this.update();
        }
    }

    public boolean exists(int index)
    {
        return this.exists(this.list, index);
    }

    public boolean exists(List list, int index)
    {
        return index >= 0 && index < list.size();
    }

    public boolean isDragging()
    {
        return this.drag.isActive();
    }

    public int getDraggingIndex()
    {
        List<T> items = this.drag.getItems();

        return items.isEmpty() ? -1 : this.indexOfItem(items.get(0));
    }

    protected void startDrag(int index, UIContext context)
    {
        if (this.exists(index))
        {
            this.drag.start(Collections.singletonList(this.list.get(index)), context.mouseX, context.mouseY);
        }
    }

    @Override
    protected boolean pressItem(int index, UIContext context)
    {
        if (this.pressArrow(index, context))
        {
            return true;
        }

        return super.pressItem(index, context);
    }

    protected boolean pressArrow(int index, UIContext context)
    {
        T element = this.visible().get(index);

        if (!this.hitsArrow(element, this.contentX(context)))
        {
            return false;
        }

        this.cursor = index;
        this.toggle(element);

        return true;
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (!context.isFocused() && this.area.isInside(context) && context.getKeyAction() != KeyAction.RELEASED)
        {
            int key = context.getKeyCode();
            int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : (key == GLFW.GLFW_KEY_RIGHT ? 1 : 0);
            int focus = dx == 0 ? -1 : this.focusIndex();

            if (focus >= 0 && focus < this.visible().size())
            {
                T element = this.visible().get(focus);
                Boolean expanded = this.branch(element);

                if (expanded != null && expanded != (dx > 0))
                {
                    this.cursor = focus;
                    this.toggle(element);

                    return true;
                }
            }
        }

        return super.subKeyPressed(context);
    }

    @Override
    protected void applySelectionOnClick(T item, int index)
    {
        this.applySelectionOnClick(this.isFiltering() ? this.filtered.get(index).b : index);
    }

    protected void applySelectionOnClick(int index)
    {
        if (this.multi && Window.isShiftPressed() && this.isSelected())
        {
            this.selection.range(this.list.get(index), null, this.visible());
        }
        else if (this.multi && Window.isCtrlPressed())
        {
            this.toggleIndex(index);
        }
        else if (!this.selection.contains(this.list.get(index)) || !this.selection.isGroup())
        {
            this.setIndex(index);
        }
        else
        {
            this.pendingNarrow = index;
        }
    }

    @Override
    protected void release()
    {
        int narrow = this.pendingNarrow;
        boolean dragged = this.drag.isActive();

        this.pendingNarrow = -1;

        super.release();

        if (narrow != -1 && !dragged && this.exists(narrow))
        {
            this.setIndex(narrow);
            this.fireCallback();
        }
    }

    @Override
    protected List<T> dragPayload(T item)
    {
        if (this.isFiltering())
        {
            return null;
        }

        return super.dragPayload(item);
    }

    @Override
    protected void reorder(List<T> items, int insertion)
    {
        int slot = insertion;

        for (T item : this.inViewOrder(items))
        {
            int from = this.indexOfItem(item);

            if (from == -1)
            {
                continue;
            }

            int to = from < slot ? slot - 1 : slot;

            if (!this.exists(to))
            {
                continue;
            }

            if (to != from)
            {
                this.handleSwap(from, to);
            }

            slot = to + 1;
        }
    }

    protected List<T> inViewOrder(List<T> items)
    {
        List<T> ordered = new ArrayList<>();

        for (T row : this.list)
        {
            if (this.selection.indexOf(items, row) != -1)
            {
                ordered.add(row);
            }
        }

        return ordered;
    }

    protected void handleSwap(int from, int to)
    {
        T value = this.list.remove(from);

        this.list.add(to, value);
        this.setIndex(to);
    }

    @Override
    protected void renderContent(UIContext context)
    {
        this.renderList(context);

        if (this.emptyLabel != null && this.list.isEmpty())
        {
            EmptyStateRenderer.renderRightClickHere(context, this.area, this.emptyLabel, this.emptyBackground.getAsInt());
        }
    }

    @Override
    protected void renderDragGhost(UIContext context)
    {
        int index = this.getDraggingIndex();

        if (!this.exists(index))
        {
            return;
        }

        int x = context.mouseX + 6;
        int y = context.mouseY - this.scroll.scrollItemSize / 2;

        this.renderListElement(context, this.list.get(index), index, x, y, true, true);

        int carried = this.drag.getItems().size();

        if (carried > 1)
        {
            context.batcher.textCard(String.valueOf(carried), x - 4, y - 4, Colors.WHITE, Colors.A100 | BBSSettings.primaryColor.get(), 3);
        }
    }

    public void renderList(UIContext context)
    {
        int i = 0;

        if (this.isFiltering())
        {
            for (Pair<T, Integer> element : this.filtered)
            {
                i = this.renderElement(context, element.a, i, element.b, false);

                if (i == -1)
                {
                    break;
                }
            }
        }
        else
        {
            for (T element : this.list)
            {
                i = this.renderElement(context, element, i, i, false);

                if (i == -1)
                {
                    break;
                }
            }
        }
    }

    public int renderElement(UIContext context, T element, int i, int index, boolean postDraw)
    {
        int mouseX = context.mouseX;
        int mouseY = context.mouseY;
        int s = this.scroll.scrollItemSize;

        int xSide = this.area.w;
        int ySide = this.scroll.scrollItemSize;

        int x = this.area.x;
        int y = this.area.y + i * s - (int) this.scroll.getScroll();

        int low = this.area.y;
        int high =this.area.ey();

        if (y + s < low || (!this.isFiltering() && this.drag.isDragging(element)))
        {
            return i + 1;
        }

        if (y >= high)
        {
            return -1;
        }

        boolean hover = mouseX >= x && mouseY >= y && mouseX < x + xSide && mouseY < y + ySide;
        boolean selected = this.current.contains(index);

        if (postDraw)
        {
            this.renderPostListElement(context, element, index, x, y, hover, selected);
        }
        else
        {
            this.renderListElement(context, element, index, x, y, hover, selected);
        }

        return i + 1;
    }

    public void renderPostListElement(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {}

    public void renderListElement(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {
        int h = this.scroll.scrollItemSize;

        RowStyle.row(context.batcher, x, y, this.area.w, h, this.rowColor(element), this.isHeader(element), hover, selected);

        if (this.drag.isTarget(element))
        {
            RowStyle.dropTarget(context.batcher, x, y, this.area.w, h);
        }

        this.renderElementPart(context, element, i, x, y, hover, selected);
    }

    protected void renderElementPart(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {
        int textX = x + this.rowContentX(element) + (this.branch(element) != null ? ARROW_SLOT : 0);

        this.renderArrow(context, element, x, y, hover || selected);
        context.batcher.textShadow(this.elementToString(context, i, element), textX, y + (this.scroll.scrollItemSize - context.batcher.getFont().getHeight()) / 2, RowStyle.textColor(hover || selected));
    }

    protected String elementToString(UIContext context, int i, T element)
    {
        return element.toString();
    }

    private class CurrentIndices extends AbstractList<Integer>
    {
        @Override
        public Integer get(int index)
        {
            return UIList.this.indexOfItem(UIList.this.selection.getItems().get(index));
        }

        @Override
        public int size()
        {
            return UIList.this.selection.size();
        }

        @Override
        public boolean add(Integer index)
        {
            if (index == null || !UIList.this.exists(index))
            {
                return false;
            }

            T item = UIList.this.list.get(index);

            if (UIList.this.selection.contains(item))
            {
                return false;
            }

            UIList.this.selection.add(item, null);

            return true;
        }

        @Override
        public void add(int position, Integer index)
        {
            this.add(index);
        }

        @Override
        public Integer remove(int index)
        {
            T item = UIList.this.selection.getItems().get(index);
            int removed = UIList.this.indexOfItem(item);

            UIList.this.selection.remove(item);

            return removed;
        }

        @Override
        public void clear()
        {
            UIList.this.selection.clear();
        }

        @Override
        public boolean contains(Object o)
        {
            return this.indexOf(o) != -1;
        }

        @Override
        public int indexOf(Object o)
        {
            if (!(o instanceof Integer index) || !UIList.this.exists(index))
            {
                return -1;
            }

            return UIList.this.selection.indexOf(UIList.this.selection.getItems(), UIList.this.list.get(index));
        }
    }
}
