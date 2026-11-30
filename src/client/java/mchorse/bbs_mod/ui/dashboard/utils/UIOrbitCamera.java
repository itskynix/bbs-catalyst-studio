package mchorse.bbs_mod.ui.dashboard.utils;

import mchorse.bbs_mod.camera.OrbitCamera;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.IUIElement;
import mchorse.bbs_mod.ui.utils.Area;


public class UIOrbitCamera implements IUIElement
{
    private static final String POINTER = "flight_free_look";

    public OrbitCamera orbit = new OrbitCamera();
    private boolean control;
    private boolean enabled = true;
    private boolean freeLook;
    private boolean pickUpMouse;

    public boolean canControl()
    {
        return this.control;
    }

    public boolean getControl()
    {
        return this.control;
    }

    public void setControl(boolean control)
    {
        this.control = control;

        if (!control)
        {
            this.setFreeLook(false);
        }
    }

    public boolean isFreeLook()
    {
        return this.freeLook;
    }

    public void setFreeLook(boolean freeLook)
    {
        if (this.freeLook == freeLook)
        {
            return;
        }

        if (freeLook && (Window.isMouseButtonPressed(0) || Window.isMouseButtonPressed(1) || Window.isMouseButtonPressed(2)))
        {
            return;
        }

        this.freeLook = freeLook;
        this.orbit.setFreeLook(freeLook);

        this.pickUpMouse = true;

        Window.setCursorHidden(POINTER, freeLook);
    }

    public void setEnabled(boolean enabled)
    {
        this.enabled = enabled;
    }

    @Override
    public IUIElement mouseClicked(UIContext context)
    {
        if (mchorse.bbs_mod.physics.PhysicsToolController.capturesMouse(context))
        {
            return null;
        }

        int i = this.orbit.canStart(context);

        if (i >= 0)
        {
            this.orbit.start(i, context.mouseX, context.mouseY);

            return this;
        }

        return null;
    }

    @Override
    public IUIElement mouseScrolled(UIContext context)
    {
        if (!this.control)
        {
            return null;
        }

        return this.orbit.scroll((int) context.mouseWheel) ? this : null;
    }

    @Override
    public IUIElement mouseReleased(UIContext context)
    {
        this.orbit.release();

        if (this.freeLook)
        {
            this.orbit.cache(context.mouseX, context.mouseY);
        }

        return null;
    }

    @Override
    public void render(UIContext context)
    {
        if (!this.control)
        {
            this.orbit.cache(context.mouseX, context.mouseY);

            return;
        }

        if (this.freeLook)
        {
            Window.setCursorHidden(POINTER, true);
        }

        if (this.pickUpMouse)
        {
            this.orbit.cache(context.mouseX, context.mouseY);

            this.pickUpMouse = false;
        }

        this.orbit.drag(context.mouseX, context.mouseY);
        this.orbit.update(context);
    }

    @Override
    public boolean isEnabled()
    {
        return this.enabled;
    }

    @Override
    public boolean canBeRendered(Area area)
    {
        return true;
    }
}
