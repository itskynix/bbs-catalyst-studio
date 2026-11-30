package mchorse.bbs_mod.ui.framework.elements.input.items;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.DoubleClick;
import mchorse.bbs_mod.ui.utils.Marquee;
import mchorse.bbs_mod.ui.utils.Scroll;
import mchorse.bbs_mod.ui.utils.keys.KeyAction;
import mchorse.bbs_mod.utils.colors.Colors;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.Consumer;

public abstract class UIItems<T> extends UIElement
{
    public Scroll scroll;

    public final Selection<T> selection;
    public final ItemDrag<T> drag;
    public final Marquee marquee = new Marquee();
    protected final DoubleClick<T> doubleClick;

    public Consumer<List<T>> callback;

    public boolean multi;

    public boolean sorting;

    public int background;

    protected int cursor = -1;

    private final List<T> marqueeBase = new ArrayList<>();

    private final Area cell = new Area();

    public UIItems(Consumer<List<T>> callback)
    {
        this(callback, null);
    }

    public UIItems(Consumer<List<T>> callback, BiPredicate<T, T> same)
    {
        this(callback, same, null, null);
    }

    public UIItems(Consumer<List<T>> callback, BiPredicate<T, T> same, Selection<T> selection, ItemDrag<T> drag)
    {
        super();

        this.callback = callback;
        this.selection = selection == null ? new Selection<>(same) : selection;
        this.drag = drag == null ? new ItemDrag<>(same) : drag;
        this.doubleClick = new DoubleClick<>(same != null);
        this.scroll = new Scroll(this.area, 20);
    }

    public UIItems<T> background()
    {
        return this.background(Colors.A50);
    }

    public UIItems<T> background(int color)
    {
        this.background = color;

        return this;
    }

    public UIItems<T> multi()
    {
        this.multi = true;

        return this;
    }

    public UIItems<T> sorting()
    {
        this.sorting = true;

        return this;
    }

    public UIItems<T> cancelScrollEdge()
    {
        this.scroll.cancelScrollEdge = true;

        return this;
    }

    protected abstract List<T> visible();

    protected abstract int indexAt(int x, int y);

    protected abstract void areaOf(int index, Area out);

    protected abstract int insertionAt(int x, int y);

    protected abstract int contentSize();

    protected abstract int step(int index, int dx, int dy);

    protected int originX()
    {
        return this.area.x;
    }

    protected int originY()
    {
        return this.area.y - (int) this.scroll.getScroll();
    }

    protected int contentX(UIContext context)
    {
        return context.mouseX - this.originX();
    }

    protected int contentY(UIContext context)
    {
        return context.mouseY - this.originY();
    }

    protected boolean hasOwnScroll()
    {
        return true;
    }

    protected Object scope()
    {
        return null;
    }

    protected boolean onOpen(T item)
    {
        return false;
    }

    protected boolean onDelete(List<T> items)
    {
        return false;
    }

    protected void reorder(List<T> items, int insertion)
    {}

    protected void onDrop(Object target, List<T> items)
    {}

    protected List<T> selected()
    {
        return new ArrayList<>(this.selection.getItems());
    }

    protected void fireCallback()
    {
        if (this.callback != null)
        {
            this.callback.accept(this.selected());
        }
    }

    public void selectAll()
    {
        if (this.multi)
        {
            this.selection.setAll(this.visible());
        }
    }

    protected boolean clearsOnEmpty()
    {
        return false;
    }

    protected void applySelectionOnClick(T item, int index)
    {
        if (this.multi && Window.isShiftPressed() && !this.selection.isEmpty())
        {
            this.selection.range(item, this.scope(), this.visible());
        }
        else if (this.multi && Window.isCtrlPressed())
        {
            this.selection.toggle(item, this.scope());
        }
        else if (!this.selection.contains(item) || !this.selection.isGroup())
        {
            this.selection.set(item, this.scope());
        }
    }

    protected List<T> dragPayload(T item)
    {
        if (!this.sorting || !this.selection.contains(item))
        {
            return null;
        }

        return this.selection.isGroup() ? new ArrayList<>(this.selection.getItems()) : Collections.singletonList(item);
    }

    protected void scrollIntoView(int index)
    {
        if (this.hasOwnScroll())
        {
            this.areaOf(index, this.cell);
            this.scroll.scrollIntoView(this.scroll.direction.getPosition(this.cell, 0F), this.scroll.direction.getSide(this.cell));
        }
    }

    @Override
    public void resize()
    {
        super.resize();

        this.scroll.clamp();
        this.scroll.updateTarget();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.hasOwnScroll() && this.scroll.mouseClicked(context))
        {
            return true;
        }

        if (this.hasOwnScroll() && this.scroll.startAutoscroll(context))
        {
            return true;
        }

        if (!this.area.isInside(context) || context.mouseButton != 0)
        {
            return false;
        }

        int x = this.contentX(context);
        int y = this.contentY(context);
        int index = this.indexAt(x, y);

        if (index >= 0 && index < this.visible().size())
        {
            return this.pressItem(index, context);
        }

        return this.pressEmpty(context);
    }

    protected boolean pressItem(int index, UIContext context)
    {
        T item = this.visible().get(index);
        boolean twice = this.doubleClick.hit(item);

        this.applySelectionOnClick(item, index);
        this.cursor = index;

        List<T> payload = this.dragPayload(item);

        if (payload != null && !payload.isEmpty())
        {
            this.drag.start(payload, context.mouseX, context.mouseY);
        }

        this.fireCallback();

        if (twice)
        {
            this.onOpen(item);
        }

        return true;
    }

    protected boolean pressEmpty(UIContext context)
    {
        boolean extending = Window.isShiftPressed() || Window.isCtrlPressed();

        if (this.clearsOnEmpty() && !extending)
        {
            this.selection.clear();
            this.fireCallback();
        }

        if (!this.multi || !extending)
        {
            return this.clearsOnEmpty();
        }

        this.marqueeBase.clear();
        this.marqueeBase.addAll(this.selection.getItems());

        this.marquee.press(this.contentX(context), this.contentY(context));

        return true;
    }

    @Override
    public boolean subMouseScrolled(UIContext context)
    {
        return this.hasOwnScroll() && this.scroll.mouseScroll(context);
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        this.release();
        this.scroll.mouseReleased(context);

        return super.subMouseReleased(context);
    }

    protected void release()
    {
        if (this.marquee.isPressed())
        {
            boolean applied = this.marquee.isActive();

            this.marquee.reset();
            this.marqueeBase.clear();

            if (applied)
            {
                this.fireCallback();
            }
        }

        if (this.drag.isPressed())
        {
            if (this.drag.isActive())
            {
                this.drop();
            }

            this.drag.reset();
        }
    }

    private void drop()
    {
        List<T> items = new ArrayList<>(this.drag.getItems());
        Object target = this.drag.getTarget();

        if (target == this)
        {
            if (this.drag.getInsertion() >= 0)
            {
                this.reorder(items, this.drag.getInsertion());
            }
        }
        else if (target != null)
        {
            this.onDrop(target, items);
        }
    }

    protected void reportDropTarget(int x, int y)
    {
        this.drag.setTarget(this, this.insertionAt(x, y));
    }

    protected void updateDropTarget(boolean inside, int x, int y)
    {
        this.drag.clearTarget();

        if (inside)
        {
            this.reportDropTarget(x, y);
        }
    }

    protected void updateGestures(UIContext context)
    {
        if (this.hasOwnScroll())
        {
            this.scroll.drag(context);
        }

        if ((this.drag.isPressed() || this.marquee.isPressed()) && !Window.isMouseButtonPressed(GLFW.GLFW_MOUSE_BUTTON_LEFT))
        {
            this.release();
        }

        boolean inside = this.area.isInside(context);
        int x = this.contentX(context);
        int y = this.contentY(context);

        if (this.drag.isPressed())
        {
            this.drag.update(context.mouseX, context.mouseY);

            if (this.drag.isActive())
            {
                this.updateDropTarget(inside, x, y);
            }
        }

        if (this.marquee.isPressed())
        {
            this.marquee.update(x, y);

            if (this.marquee.isActive())
            {
                this.applyMarquee();
            }
        }

        if (this.hasOwnScroll() && (this.drag.isActive() || this.marquee.isActive()))
        {
            this.scroll.autoScrollAt(context.mouseX, context.mouseY, Scroll.AUTO_SCROLL_EDGE, Scroll.AUTO_SCROLL_SPEED);
        }
    }

    protected void applyMarquee()
    {
        List<T> visible = this.visible();
        Area band = this.marquee.getArea();

        this.selection.setAll(this.marqueeBase);

        for (int i = 0; i < visible.size(); i++)
        {
            this.areaOf(i, this.cell);

            if (this.cell.intersects(band))
            {
                this.selection.add(visible.get(i), this.scope());
            }
        }
    }

    @Override
    protected boolean subKeyPressed(UIContext context)
    {
        if (context.isFocused() || !this.area.isInside(context) || context.getKeyAction() == KeyAction.RELEASED)
        {
            return false;
        }

        List<T> visible = this.visible();

        if (visible.isEmpty())
        {
            return false;
        }

        int key = context.getKeyCode();
        boolean pressed = context.getKeyAction() == KeyAction.PRESSED;

        if (key == GLFW.GLFW_KEY_A && Window.isCtrlPressed() && pressed)
        {
            if (!this.multi)
            {
                return false;
            }

            this.selectAll();
            this.fireCallback();

            return true;
        }

        if (key == GLFW.GLFW_KEY_ENTER && pressed)
        {
            T first = this.selection.getFirst();

            return first != null && this.onOpen(first);
        }

        if (key == GLFW.GLFW_KEY_DELETE && pressed)
        {
            return !this.selection.isEmpty() && this.onDelete(new ArrayList<>(this.selection.getItems()));
        }

        int last = visible.size() - 1;
        int target;

        if (key == GLFW.GLFW_KEY_HOME)
        {
            target = 0;
        }
        else if (key == GLFW.GLFW_KEY_END)
        {
            target = last;
        }
        else
        {
            int dx = key == GLFW.GLFW_KEY_LEFT ? -1 : (key == GLFW.GLFW_KEY_RIGHT ? 1 : 0);
            int dy = key == GLFW.GLFW_KEY_UP ? -1 : (key == GLFW.GLFW_KEY_DOWN ? 1 : 0);

            if (dx == 0 && dy == 0)
            {
                return false;
            }

            int from = this.focusIndex();

            target = from < 0 ? (dx + dy > 0 ? 0 : last) : this.step(from, dx, dy);
        }

        if (target < 0 || target > last)
        {
            return false;
        }

        T item = visible.get(target);

        if (this.multi && Window.isShiftPressed())
        {
            this.selection.range(item, this.scope(), visible);
        }
        else
        {
            this.selection.set(item, this.scope());
        }

        this.cursor = target;
        this.scrollIntoView(target);
        this.fireCallback();

        return true;
    }

    protected int focusIndex()
    {
        List<T> visible = this.visible();

        if (this.cursor >= 0 && this.cursor < visible.size())
        {
            return this.cursor;
        }

        T anchor = this.selection.getAnchor() != null ? this.selection.getAnchor() : this.selection.getFirst();

        return this.selection.indexOf(visible, anchor);
    }

    @Override
    public void render(UIContext context)
    {
        this.updateGestures(context);

        if (Colors.getA(this.background) > 0)
        {
            this.area.render(context.batcher, this.background);
        }

        if (this.hasOwnScroll())
        {
            context.batcher.clip(this.area, context);
        }

        this.renderContent(context);

        if (this.drag.isActive() && this.drag.getTarget() == this)
        {
            this.renderInsertion(context, this.drag.getInsertion());
        }

        this.marquee.render(context, this.originX(), this.originY());

        if (this.hasOwnScroll())
        {
            this.scroll.renderScrollbar(context.batcher);
            context.batcher.unclip(context);
        }

        this.renderLockedArea(context);

        super.render(context);

        if (this.drag.isActive())
        {
            this.renderDragGhost(context);
        }
    }

    protected abstract void renderContent(UIContext context);

    protected void renderDragGhost(UIContext context)
    {}

    protected int insertionInset(int insertion)
    {
        return 0;
    }

    protected void renderInsertion(UIContext context, int insertion)
    {
        int size = this.visible().size();

        if (insertion < 0 || size == 0)
        {
            return;
        }

        int y;

        if (insertion < size)
        {
            this.areaOf(insertion, this.cell);
            y = this.cell.y;
        }
        else
        {
            this.areaOf(size - 1, this.cell);
            y = this.cell.ey();
        }

        int sy = this.originY() + y;

        context.batcher.box(this.area.x + this.insertionInset(insertion), sy - 1, this.area.ex(), sy + 1, Colors.A100 | BBSSettings.primaryColor.get());
    }
}
