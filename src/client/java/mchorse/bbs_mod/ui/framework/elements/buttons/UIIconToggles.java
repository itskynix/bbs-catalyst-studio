package mchorse.bbs_mod.ui.framework.elements.buttons;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class UIIconToggles extends UIIconStrip<UIIconToggles>
{
    protected final List<Toggle> toggles = new ArrayList<>();

    protected int last = -1;

    public UIIconToggles(Consumer<UIIconToggles> callback)
    {
        super(callback);
    }

    public UIIconToggles add(Icon icon, IKey tooltip, boolean value)
    {
        Toggle toggle = new Toggle(null);

        toggle.own = value;
        toggle.getter = () -> toggle.own;
        toggle.setter = (v) -> toggle.own = v;

        return this.add(icon, tooltip, toggle);
    }

    public UIIconToggles add(Icon icon, IKey label, IKey comment, boolean value)
    {
        return this.add(icon, tooltip(label, comment), value);
    }

    public UIIconToggles add(Icon icon, IKey label, Supplier<ValueBoolean> value)
    {
        return this.add(icon, label, null, value);
    }

    public UIIconToggles add(Icon icon, IKey label, Supplier<Boolean> getter, Consumer<Boolean> setter)
    {
        return this.add(icon, label, null, getter, setter);
    }

    public UIIconToggles add(Icon icon, IKey label, IKey comment, Supplier<ValueBoolean> value)
    {
        Toggle toggle = new Toggle(value);

        toggle.getter = () ->
        {
            ValueBoolean current = value.get();

            return current != null && current.get();
        };
        toggle.setter = (v) ->
        {
            ValueBoolean current = value.get();

            if (current != null)
            {
                current.set(v);
            }
        };

        return this.add(icon, tooltip(label, comment), toggle);
    }

    public UIIconToggles add(Icon icon, IKey label, IKey comment, Supplier<Boolean> getter, Consumer<Boolean> setter)
    {
        Toggle toggle = new Toggle(null);

        toggle.getter = getter;
        toggle.setter = setter;

        return this.add(icon, tooltip(label, comment), toggle);
    }

    private UIIconToggles add(Icon icon, IKey tooltip, Toggle toggle)
    {
        this.addItem(icon, tooltip);
        this.toggles.add(toggle);

        return this;
    }

    public UIIconToggles resettable()
    {
        this.context((menu) ->
        {
            List<BaseValue> values = this.changedValues();

            if (values.isEmpty())
            {
                return;
            }

            menu.action(Icons.UNDO, UIKeys.VALUE_RESET, () -> values.forEach(BaseValue::reset));
        });

        return this;
    }

    public boolean getValue(int index)
    {
        return this.has(index) && this.toggles.get(index).getter.get();
    }

    public void setValue(int index, boolean value)
    {
        if (this.has(index))
        {
            this.toggles.get(index).setter.accept(value);
        }
    }

    public int getLastToggled()
    {
        return this.last;
    }

    private List<BaseValue> changedValues()
    {
        List<BaseValue> values = new ArrayList<>();

        for (Toggle toggle : this.toggles)
        {
            BaseValue value = toggle.value == null ? null : toggle.value.get();

            if (value != null && !value.isDefault())
            {
                values.add(value);
            }
        }

        return values;
    }

    private boolean has(int index)
    {
        return index >= 0 && index < this.toggles.size();
    }

    private static IKey tooltip(IKey label, IKey comment)
    {
        if (label == null)
        {
            return null;
        }

        return comment == null ? label : IKey.comp(Arrays.asList(label, IKey.constant("\n"), comment));
    }

    @Override
    protected UIIconToggles get()
    {
        return this;
    }

    @Override
    protected boolean isActive(int index)
    {
        return this.getValue(index);
    }

    @Override
    protected boolean pick(int index)
    {
        this.setValue(index, !this.getValue(index));
        this.last = index;

        return true;
    }

    private static class Toggle
    {
        public final Supplier<? extends BaseValue> value;

        public Supplier<Boolean> getter;
        public Consumer<Boolean> setter;

        public boolean own;

        public Toggle(Supplier<? extends BaseValue> value)
        {
            this.value = value;
        }
    }
}
