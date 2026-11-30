package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.input.list.UIList;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.framework.elements.utils.RowStyle;
import mchorse.bbs_mod.ui.utils.UIConstants;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

public class UIEntryList<T> extends UIList<T>
{
    private final Function<T, String> names;
    private Predicate<T> broken = (entry) -> false;

    public UIEntryList(Consumer<List<T>> callback, Function<T, String> names)
    {
        super(callback);

        this.names = names;
        this.scroll.scrollItemSize = UIConstants.LIST_ITEM_HEIGHT;
        this.background();
    }

    public UIEntryList<T> broken(Predicate<T> broken)
    {
        this.broken = broken;

        return this;
    }

    public T getAtCursor(UIContext context)
    {
        int index = this.getIndexAtCursor(context);

        return index < 0 ? null : this.list.get(index);
    }

    @Override
    protected String elementToString(UIContext context, int i, T element)
    {
        return this.names.apply(element);
    }

    protected int rowColor(T element, boolean lit)
    {
        return this.broken.test(element) ? RowStyle.textColor(lit, Colors.NEGATIVE) : RowStyle.textColor(lit);
    }

    protected int rowContentEnd(int x)
    {
        return x + this.area.w - 4 - this.scroll.getScrollbarArea().w;
    }

    @Override
    protected void renderElementPart(UIContext context, T element, int i, int x, int y, boolean hover, boolean selected)
    {
        FontRenderer font = context.batcher.getFont();
        int textX = x + this.rowContentX(element);
        String label = font.limitToWidth(this.elementToString(context, i, element), this.rowContentEnd(x) - textX);

        context.batcher.textShadow(label, textX, y + (this.scroll.scrollItemSize - font.getHeight()) / 2, this.rowColor(element, hover || selected));
    }
}
