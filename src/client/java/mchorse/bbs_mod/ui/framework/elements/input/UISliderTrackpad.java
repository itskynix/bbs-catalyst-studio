package mchorse.bbs_mod.ui.framework.elements.input;

import mchorse.bbs_mod.ui.framework.elements.windows.UIGlassTextbox;
import mchorse.bbs_mod.ui.framework.elements.windows.UIGlassSlider;
import java.util.function.Consumer;

import org.lwjgl.glfw.GLFW;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.utils.FontRenderer;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Colors;

public class UISliderTrackpad extends UINumericInput<UISliderTrackpad>
{
    private static final float VALUE_ALPHA = 0.75F;
    private static final float DRAG_VALUE_ALPHA = 0.92F;
    private static final float MARKER_ALPHA = 0.55F;

    private static final double SLOW_DRAG = 0.25D;
    private static final double PRECISE_DRAG = 0.05D;

    private static final double SLOW_STEPS = 5D;
    private static final double PRECISE_STEPS = 25D;

    private static final double AUTO_STEPS = 100D;

    private static final double CLEAN_LIMIT = 0.000001D;

    private static final int DRAG_THRESHOLD = 3;

    public double snap;

    protected final Area handleArea = new Area();

    protected boolean wasInside;
    protected boolean dragging;
    protected int initialX;

    protected double startValue;

    protected double anchorValue;

    public UISliderTrackpad()
    {
        this(null);
    }

    public UISliderTrackpad(Consumer<Double> callback)
    {
        super(callback);
    }

    public UISliderTrackpad snap(double snap)
    {
        this.snap = snap;

        return this;
    }

    @Override
    public boolean isDragging()
    {
        return this.dragging;
    }

    protected boolean hasSliderRange()
    {
        return Double.isFinite(this.min) && Double.isFinite(this.max) && this.max > this.min;
    }

    protected int getHandleWidth()
    {
        return Math.min(Math.max(this.area.h / 3, 6), 10);
    }

    protected int getHandlePadding()
    {
        return this.getHandleWidth() / 2;
    }

    protected int getTrackWidth()
    {
        return Math.max(this.area.w - this.getHandlePadding() * 2, 1);
    }

    protected float getProgress()
    {
        if (!this.hasSliderRange())
        {
            return 0F;
        }

        return (float) MathUtils.clamp((this.value - this.min) / (this.max - this.min), 0D, 1D);
    }

    protected int getHandleCenter()
    {
        int handleMinX = this.area.x + this.getHandlePadding();

        return handleMinX + Math.round(this.getTrackWidth() * this.getProgress());
    }

    protected void updateHandleArea()
    {
        if (!this.hasSliderRange())
        {
            this.handleArea.set(this.area.x, this.area.y, 0, this.area.h);

            return;
        }

        int handleWidth = this.getHandleWidth();
        int handleCenter = this.getHandleCenter();

        this.handleArea.set(handleCenter - handleWidth / 2, this.area.y, handleWidth, this.area.h);
    }

    protected static double niceStep(double raw)
    {
        if (!(raw > 0D) || !Double.isFinite(raw))
        {
            return 0D;
        }

        double decade = Math.pow(10D, Math.floor(Math.log10(raw)));
        double mantissa = raw / decade;

        double nice = mantissa <= 1.000001D ? 1D : (mantissa <= 2.000001D ? 2D : (mantissa <= 5.000001D ? 5D : 10D));

        return nice * decade;
    }

    protected static double clean(double value)
    {
        if (!Double.isFinite(value) || Math.abs(value) >= 1e9D)
        {
            return value;
        }

        return Math.rint(value * 1e6D) / 1e6D;
    }

    protected double getBaseStep()
    {
        if (this.snap > 0D)
        {
            return this.snap;
        }

        return this.hasSliderRange() ? niceStep((this.max - this.min) / AUTO_STEPS) : 0D;
    }

    protected double getStep()
    {
        double base = this.getBaseStep();

        if (base <= 0D)
        {
            return 0D;
        }

        if (Window.isAltPressed())
        {
            base /= PRECISE_STEPS;
        }
        else if (Window.isShiftPressed())
        {
            base /= SLOW_STEPS;
        }

        return this.integer ? Math.max(1D, Math.rint(base)) : base;
    }

    protected double snapValue(double value)
    {
        double step = Window.isCtrlPressed() && this.increment > 0D ? this.increment : this.getStep();

        if (step <= 0D)
        {
            return value;
        }

        double snapped = Math.rint(value / step) * step;

        return step >= CLEAN_LIMIT ? clean(snapped) : snapped;
    }

    protected double getValueFromMouse(int mouseX)
    {
        int left = this.area.x + this.getHandlePadding();
        double factor = MathUtils.clamp((mouseX - left) / (double) this.getTrackWidth(), 0D, 1D);

        return this.snapValue(this.min + factor * (this.max - this.min));
    }

    protected double getDraggedValue(int mouseX)
    {
        int dx = mouseX - this.initialX;

        if (!this.hasSliderRange())
        {
            double diff = (Math.abs(dx) - DRAG_THRESHOLD) * this.getValueModifier();

            return diff < 0D ? this.anchorValue : this.snapValue(this.anchorValue + (dx < 0 ? -diff : diff));
        }

        return this.snapValue(this.anchorValue + (dx / (double) this.getTrackWidth()) * (this.max - this.min) * this.getDragPrecision());
    }

    protected double getDragPrecision()
    {
        if (Window.isAltPressed())
        {
            return PRECISE_DRAG;
        }
        else if (Window.isShiftPressed())
        {
            return SLOW_DRAG;
        }

        return 1D;
    }

    protected void applyValue(double value)
    {
        if (this.value == this.normalize(value))
        {
            return;
        }

        if (this.delayedInput)
        {
            this.setValue(value);
        }
        else
        {
            this.setValueAndNotify(value);
        }
    }

    protected void updateDragging(int mouseX)
    {
        this.applyValue(this.getDraggedValue(mouseX));
    }

    protected void beginDragging(UIContext context)
    {
        this.dragging = true;
        this.initialX = context.mouseX;
        this.startValue = this.value;

        if (this.hasSliderRange() && !this.handleArea.isInside(context))
        {
            this.applyValue(this.getValueFromMouse(context.mouseX));
        }

        this.anchorValue = this.value;

        this.emitDragStart();
    }

    protected void stopDragging()
    {
        this.dragging = false;
        this.wasInside = false;
    }

    protected void cancelDragging()
    {
        this.setValueAndNotify(this.startValue);
        this.stopDragging();
    }

    @Override
    public void resize()
    {
        super.resize();
        this.updateHandleArea();
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.allowCanceling && context.mouseButton == 1 && this.dragging)
        {
            this.cancelDragging();

            return true;
        }

        if (context.mouseButton == 2 && this.area.isInside(context))
        {
            context.focus(this);
            this.selectAll(context);

            return true;
        }

        this.wasInside = this.area.isInside(context);
        this.updateHandleArea();

        if (context.mouseButton == 0)
        {
            if (this.textbox.isFocused())
            {
                this.textbox.mouseClicked(context.mouseX, context.mouseY, context.mouseButton);

                if (!this.textbox.isFocused())
                {
                    context.focus(null);
                }
            }

            if (this.wasInside && !this.textbox.isFocused())
            {
                this.beginDragging(context);
            }
        }

        return context.mouseButton == 0 && this.wasInside;
    }

    @Override
    public boolean subMouseReleased(UIContext context)
    {
        if (context.mouseButton == 1 && this.dragging)
        {
            this.cancelDragging();

            return true;
        }

        this.textbox.mouseReleased(context.mouseX, context.mouseY, context.mouseButton);

        if (this.delayedInput && this.dragging)
        {
            this.setValueAndNotify(this.value);
        }

        if (this.dragging)
        {
            this.emitDragEnd();
        }

        this.stopDragging();

        return super.subMouseReleased(context);
    }

    @Override
    protected boolean subMouseScrolled(UIContext context)
    {
        if (this.dragging)
        {
            updateAmplifier(context);

            return true;
        }

        if (this.area.isInside(context) && context.hasNotScrolledForMore(500) && BBSSettings.enableTrackpadScrolling.get())
        {
            if (context.mouseWheel > 0)
            {
                this.setValueFromGesture(this.value + this.getValueModifier());
            }
            else
            {
                this.setValueFromGesture(this.value - this.getValueModifier());
            }

            return true;
        }

        return super.subMouseScrolled(context);
    }

    @Override
    public boolean subKeyPressed(UIContext context)
    {
        if (this.dragging && context.isPressed(GLFW.GLFW_KEY_ESCAPE))
        {
            this.cancelDragging();

            return true;
        }

        return super.subKeyPressed(context);
    }

    @Override
    public void render(UIContext context)
    {
        if (this.dragging)
        {
            if (this.isFocused())
            {
                context.unfocus();
            }

            this.updateDragging(context.mouseX);
        }

        this.updateHandleArea();

        if (this.textbox.isFocused())
        {
            this.textbox.render(context);
        }
        else
        {
            int primary = BBSSettings.primaryColor.get();
            int fillX = MathUtils.clamp(this.getHandleCenter(), this.area.x, this.area.ex());
            int fillColor = Colors.setA(primary, this.dragging ? DRAG_VALUE_ALPHA : VALUE_ALPHA);

            boolean glass = true;

            UIGlassTextbox.paintGround(context, this.area, false);

            if (this.hasSliderRange() && glass)
            {
                UIGlassSlider.paintTrack(context, this.area.x + 7, this.area.ex() - 7, this.area.ey() - 6, MathUtils.clamp(fillX, this.area.x + 7, this.area.ex() - 7), this.dragging || this.area.isInside(context), 8);
            }
            else if (this.hasSliderRange())
            {
                context.batcher.box(this.area.x, this.area.y, fillX, this.area.ey(), fillColor);
                context.batcher.box(fillX - 1, this.area.y, fillX + 1, this.area.ey(), Colors.setA(primary, MARKER_ALPHA));

                context.batcher.box(this.handleArea.x, this.handleArea.y, this.handleArea.ex(), this.handleArea.ey(), Colors.WHITE);
            }

            FontRenderer font = context.batcher.getFont();
            String label = this.forcedLabel == null ? format(this.value) : this.forcedLabel.get();

            int base = this.textbox.getColor();
            int textColor = this.dragging ? Colors.opaque(base) : Colors.setA(base, VALUE_ALPHA);
            int lx = this.area.ex() - 6 - font.getWidth(label);
            int ly = this.area.my() - font.getHeight() / 2 - (glass && this.hasSliderRange() ? 2 : 0);

            context.batcher.text(label, lx, ly, textColor);
        }

        this.renderLockedArea(context);

        super.render(context);
    }
}
