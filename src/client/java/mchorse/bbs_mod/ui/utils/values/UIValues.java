package mchorse.bbs_mod.ui.utils.values;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueNumber;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UIColor;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.input.text.UITextbox;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class UIValues
{
    public static <T extends UIElement> T resettable(T element, BaseValue value, Runnable refresh)
    {
        return resettable(element, () -> value, refresh);
    }

    public static <T extends UIElement> T resettable(T element, Supplier<? extends BaseValue> value, Runnable refresh)
    {
        resettableColor(element, value, refresh);

        element.context((menu) ->
        {
            BaseValue current = value.get();

            if (current == null || current.isDefault())
            {
                return;
            }

            menu.action(Icons.UNDO, UIKeys.VALUE_RESET, () ->
            {
                current.reset();

                if (refresh != null)
                {
                    refresh.run();
                }
            });
        });

        return element;
    }

    private static void resettableColor(UIElement element, Supplier<? extends BaseValue> value, Runnable refresh)
    {
        List<UIColor> colors = element.getChildren(UIColor.class, new ArrayList<>(), true);

        if (colors.size() != 1)
        {
            return;
        }

        colors.get(0).withDefault(() ->
        {
            BaseValue current = value.get();

            if (current == null || current.isDefault())
            {
                return null;
            }

            if (current instanceof ValueColor color)
            {
                return color.getDefaultValue().getARGBColor();
            }

            return current instanceof ValueInt integer ? integer.getDefaultValue() : null;
        }, () ->
        {
            BaseValue current = value.get();

            if (current == null)
            {
                return;
            }

            current.reset();

            if (refresh != null)
            {
                refresh.run();
            }
        });
    }

    private static <T extends UIElement> T bound(T element, Supplier<? extends BaseValue> value, Runnable read)
    {
        resettable(element, value, read);
        element.valueBinding(read);

        return element;
    }

    public static UITrackpad trackpad(Supplier<? extends BaseValueNumber<?>> value)
    {
        UITrackpad trackpad = new UITrackpad(null);

        trackpad.callback = (v) -> value.get().setNumber(v);
        trackpad.source = value;

        return bound(trackpad, value, () ->
        {
            BaseValueNumber<?> number = value.get();

            if (number == null)
            {
                return;
            }

            double current = number.get().doubleValue();

            if (current != trackpad.getValue())
            {
                trackpad.setValue(current);
            }
        });
    }

    public static UIToggle toggle(IKey label, Supplier<ValueBoolean> value)
    {
        UIToggle toggle = new UIToggle(label, false, (b) -> value.get().set(b.getValue()));

        return bound(toggle, value, () ->
        {
            ValueBoolean current = value.get();

            if (current != null && current.get() != toggle.getValue())
            {
                toggle.setValue(current.get());
            }
        });
    }

    public static UIColor color(Supplier<ValueColor> value)
    {
        UIColor[] self = new UIColor[1];
        UIColor color = new UIColor((v) -> value.get().set(Color.rgba(self[0] != null && !self[0].picker.editAlpha ? 0xFF000000 | v : v)));

        self[0] = color;

        return bound(color, value, () ->
        {
            ValueColor current = value.get();

            if (current == null)
            {
                return;
            }

            int argb = current.get().getARGBColor();

            if (argb != color.picker.color.getARGBColor())
            {
                color.setColor(argb);
            }
        });
    }

    public static UITextbox textbox(Supplier<ValueString> value)
    {
        return textbox(new UITextbox(), value);
    }

    public static UITextbox textbox(int maxLength, Supplier<ValueString> value)
    {
        return textbox(new UITextbox(maxLength, null), value);
    }

    private static UITextbox textbox(UITextbox textbox, Supplier<ValueString> value)
    {
        textbox.callback = (s) -> value.get().set(s);

        return bound(textbox, value, () ->
        {
            ValueString current = value.get();

            if (current != null && !current.get().equals(textbox.getText()))
            {
                textbox.setText(current.get());
            }
        });
    }
}
