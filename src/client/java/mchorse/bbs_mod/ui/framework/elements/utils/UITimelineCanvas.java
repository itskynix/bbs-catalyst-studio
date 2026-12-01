package mchorse.bbs_mod.ui.framework.elements.utils;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.Area;
import mchorse.bbs_mod.ui.utils.Marquee;
import mchorse.bbs_mod.ui.utils.Scale;
import mchorse.bbs_mod.ui.utils.ScrollDirection;
import mchorse.bbs_mod.utils.colors.Colors;

public abstract class UITimelineCanvas extends UIElement
{
    protected final Scale xAxis = new Scale(this.area, ScrollDirection.HORIZONTAL);

    protected final Marquee marquee = new Marquee();

    protected boolean navigating;

    protected int lastX;
    protected int lastY;
    protected int initialX;
    protected int initialY;

    protected UITimelineCanvas()
    {
        this.xAxis.floor(0D);
    }

    public static void renderCursor(UIContext context, String label, Area area, int x)
    {
        FontRenderer font = context.batcher.getFont();
        int width = font.getWidth(label) + 3;
        int color = BBSSettings.primaryColor.get();

        context.batcher.box(x, area.y, x + 1, area.ey(), color | Colors.A100);

        if (x + 1 + width > area.ex())
        {
            x -= width + 1;
        }

        context.batcher.textCard(label, x + 3, area.ey() - 2 - font.getHeight(), Colors.WHITE, Colors.setA(color, 0.78F), 2);
    }

    public Scale getXAxis()
    {
        return this.xAxis;
    }

    public int toGraphX(double value)
    {
        return (int) this.xAxis.to(value);
    }

    public double fromGraphX(int mouseX)
    {
        return this.xAxis.from(mouseX);
    }

    public boolean isSnappingToTicks()
    {
        return BBSSettings.editorSnapToTicks.get() && !Window.isShiftPressed();
    }

    public float fromGraphCursor(int mouseX)
    {
        double tick = this.fromGraphX(mouseX);

        return (float) (this.isSnappingToTicks() ? Math.round(tick) : tick);
    }

    public boolean isNavigating()
    {
        return this.navigating;
    }

    protected void setMouse(int x, int y)
    {
        this.lastX = this.initialX = x;
        this.lastY = this.initialY = y;
    }

    public void panTime(double wheelHorizontal)
    {
        this.xAxis.setShift(this.xAxis.getShift() - (25F * BBSSettings.scrollingSensitivityHorizontal.get() * wheelHorizontal) / this.xAxis.getZoom());
    }

    public void zoomTimeAt(UIContext context, double wheel)
    {
        this.xAxis.animateZoom(Scale.getAnchorX(context, this.xAxis.area), wheel, this.getZoomSpeed());
    }

    public double getZoomSpeed()
    {
        return Window.isShiftPressed() && Window.isCtrlPressed() ? 3D : 1D;
    }

    public void dragTimeBy(int dx)
    {
        this.xAxis.setShift(this.xAxis.getShift() - dx / this.xAxis.getZoom());
    }

    protected void renderMarquee(UIContext context)
    {
        if (this.marquee.isPressed())
        {
            this.marquee.update(context.mouseX, context.mouseY);
            this.marquee.render(context, 0, 0);
        }
    }
}
