package mchorse.bbs_mod.ui.forms.editors.panels.widgets;

import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Colors;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIItemSlots extends UIElement
{
    private static final int COLUMNS = 9;
    private static final int CELL = 18;

    private final Supplier<PovSlotSet> value;
    private final Consumer<PovSlotSet> callback;

    private int size;
    private int picked = -1;

    public UIItemSlots(Supplier<PovSlotSet> value, Consumer<PovSlotSet> callback)
    {
        this.value = value;
        this.callback = callback;

        this.context((menu) ->
        {
            int slot = this.picked;

            if (slot >= 0)
            {
                menu.action(Icons.CLOSE, UIKeys.ITEM_STACK_CONTEXT_RESET, () -> this.set(slot, ItemStack.EMPTY));
            }
        });
    }

    public void setSize(int size)
    {
        this.size = size;
        this.h((size + COLUMNS - 1) / COLUMNS * CELL);
    }

    private PovSlotSet get()
    {
        PovSlotSet set = this.value.get();

        return set == null ? PovSlotSet.EMPTY : set;
    }

    private void set(int slot, ItemStack stack)
    {
        this.callback.accept(this.get().resized(this.size).with(slot, stack == null ? ItemStack.EMPTY : stack.copy()));
    }

    private int cell()
    {
        return Math.min(CELL, this.area.w / COLUMNS);
    }

    private int at(UIContext context)
    {
        int cell = this.cell();

        if (cell <= 0 || !this.area.isInside(context))
        {
            return -1;
        }

        int column = (context.mouseX - this.area.x) / cell;
        int slot = column + (context.mouseY - this.area.y) / CELL * COLUMNS;

        return column < COLUMNS && slot < this.size ? slot : -1;
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        int slot = this.at(context);

        this.picked = slot;

        if (slot >= 0 && context.mouseButton == 0)
        {
            UIOverlay.addOverlay(this.getContext(), UIUnifiedPickOverlayPanel.forItem((stack) -> this.set(slot, stack), this.get().get(slot)), 0.5F, 0.75F);

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        PovSlotSet set = this.get();
        int hovered = this.at(context);
        int cell = this.cell();

        for (int slot = 0; slot < this.size; slot++)
        {
            int x = this.area.x + slot % COLUMNS * cell;
            int y = this.area.y + slot / COLUMNS * CELL;
            ItemStack stack = set.get(slot);

            context.batcher.box(x, y, x + cell - 1, y + CELL - 1, slot == hovered ? Colors.LIGHTER_GRAY : Colors.A50);

            if (!stack.isEmpty())
            {
                FormUtilsClient.getProvider().setUI(true);
                context.batcher.getContext().drawItem(stack, x + (cell - 17) / 2, y);
                context.batcher.getContext().drawItemInSlot(MinecraftClient.getInstance().textRenderer, stack, x + (cell - 17) / 2, y);
                FormUtilsClient.getProvider().setUI(false);
            }
        }

        super.render(context);
    }
}
