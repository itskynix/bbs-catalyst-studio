package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.MathUtils;
import org.lwjgl.glfw.GLFW;

import java.util.function.Supplier;

public class UISplitter extends UIDraggable
{
    public static final long DOUBLE_CLICK_MS = 300;

    private final String key;
    private final boolean fraction;
    private final float defaultValue;
    private float value;

    private float min;
    private Supplier<Float> max;

    private UIElement origin;
    private Supplier<UIElement> extent;
    private boolean fromEnd;
    private boolean vertical;
    private Runnable onChange;

    private long lastClickTime;

    public static UISplitter fraction(String key, float defaultValue, float min, float max)
    {
        return new UISplitter(key, true, defaultValue).range(min, max);
    }

    public static UISplitter pixels(String key, int defaultValue, int min, int max)
    {
        return new UISplitter(key, false, defaultValue).range(min, max);
    }

    public UISplitter(String key, boolean fraction, float defaultValue)
    {
        super(null);

        this.key = key;
        this.fraction = fraction;
        this.defaultValue = defaultValue;
        this.value = BBSSettings.editorLayoutSettings.getSplitSize(key, defaultValue);
        this.min = 0F;
        this.max = () -> fraction ? 1F : Float.MAX_VALUE;

        this.callback(this::drag);
        this.dragEnd(this::persist);
        this.cursors(GLFW.GLFW_HRESIZE_CURSOR, GLFW.GLFW_HRESIZE_CURSOR);
    }

    public UISplitter range(float min, float max)
    {
        this.min = min;
        this.max = () -> max;
        this.value = MathUtils.clamp(this.value, min, max);

        return this;
    }

    public UISplitter range(float min, Supplier<Float> max)
    {
        this.min = min;
        this.max = max;
        this.value = Math.max(this.value, min);

        return this;
    }

    public UISplitter measure(UIElement origin, UIElement extent)
    {
        return this.measure(origin, () -> extent);
    }

    public UISplitter measure(UIElement origin, Supplier<UIElement> extent)
    {
        this.origin = origin;
        this.extent = extent;

        return this;
    }

    public UISplitter measure(UIElement element)
    {
        return this.measure(element, element);
    }

    public UISplitter fromEnd()
    {
        this.fromEnd = true;

        return this;
    }

    public UISplitter vertical()
    {
        this.vertical = true;
        this.cursors(GLFW.GLFW_VRESIZE_CURSOR, GLFW.GLFW_VRESIZE_CURSOR);

        return this;
    }

    public UISplitter onChange(Runnable onChange)
    {
        this.onChange = onChange;

        return this;
    }

    public float getValue()
    {
        return this.value;
    }

    public int getPixels()
    {
        return Math.round(this.value);
    }

    public void setValue(float value)
    {
        this.apply(value);
        this.persist();
    }

    public void reset()
    {
        this.setValue(this.defaultValue);
    }

    private void apply(float value)
    {
        this.value = MathUtils.clamp(value, this.min, this.max.get());

        if (this.onChange != null)
        {
            this.onChange.run();
        }
    }

    private void persist()
    {
        BBSSettings.editorLayoutSettings.setSplitSize(this.key, this.value);
    }

    @Override
    protected boolean subMouseClicked(UIContext context)
    {
        if (context.mouseButton == 0 && this.area.isInside(context))
        {
            long now = System.currentTimeMillis();
            boolean paired = now - this.lastClickTime <= DOUBLE_CLICK_MS;

            this.lastClickTime = paired ? 0 : now;

            if (paired)
            {
                this.reset();

                return true;
            }
        }

        return super.subMouseClicked(context);
    }

    private void drag(UIContext context)
    {
        UIElement extent = this.extent == null ? null : this.extent.get();

        if (this.origin == null || extent == null)
        {
            return;
        }

        float distance;

        if (this.vertical)
        {
            distance = this.fromEnd ? this.origin.area.ey() - context.mouseY : context.mouseY - this.origin.area.y;
        }
        else
        {
            distance = this.fromEnd ? this.origin.area.ex() - context.mouseX : context.mouseX - this.origin.area.x;
        }

        if (this.fraction)
        {
            int size = this.vertical ? extent.area.h : extent.area.w;

            if (size <= 0)
            {
                return;
            }

            distance = distance / (float) size;
        }

        this.apply(distance);
    }
}
