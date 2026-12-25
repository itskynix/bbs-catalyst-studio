package mchorse.bbs_mod.ui.film.controller;

import mchorse.bbs_mod.film.EmoteMenu;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.utils.MathUtils;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.joml.Vector2d;
import org.joml.Vector2f;
import org.joml.Vector2i;

public class ActorMouseControl
{
    private static final float STICK_SENSITIVITY = 100F;

    private static final String POINTER = "actor";

    private static final int MODES = 6;

    private int mode;

    private final Vector2f stick = new Vector2f();
    private final Vector2i lastMouse = new Vector2i();

    public int getMode()
    {
        return this.mode % MODES;
    }

    public boolean isLookMode()
    {
        return this.getMode() == 0;
    }

    public Vector2f getStick()
    {
        return this.stick;
    }

    public void setMode(int mode, IEntity controlled)
    {
        this.mode = mode;

        if (controlled != null)
        {
            int index = this.getMode() - 1;

            if (index >= 0)
            {
                float[] variables = controlled.getExtraVariables();

                this.stick.set(variables[index * 2 + 1], variables[index * 2]);
            }
        }
    }

    public void applyTo(IEntity controlled)
    {
        if (this.isLookMode() || controlled == null)
        {
            return;
        }

        int index = this.getMode() - 1;
        float[] extraVariables = controlled.getExtraVariables();

        extraVariables[index * 2] = this.stick.y;
        extraVariables[index * 2 + 1] = this.stick.x;
    }

    public void trackCursor(boolean driving, boolean onModdedServer)
    {
        Mouse mouse = MinecraftClient.getInstance().mouse;
        int x = (int) mouse.getX();
        int y = (int) mouse.getY();

        if (driving && !EmoteMenu.look((x - this.lastMouse.x) / 2F, (y - this.lastMouse.y) / 2F))
        {
            if (this.isLookMode() && onModdedServer)
            {
                float cursorDeltaX = (x - this.lastMouse.x) / 2F;
                float cursorDeltaY = (y - this.lastMouse.y) / 2F;

                Vector2d look = SeatSession.turnLook(cursorDeltaX, cursorDeltaY);

                MinecraftClient.getInstance().player.changeLookDirection(look.x, look.y);
            }
            else
            {
                float xx = (y - this.lastMouse.y) / STICK_SENSITIVITY;
                float yy = (x - this.lastMouse.x) / STICK_SENSITIVITY;

                this.stick.add(xx, yy);
                this.stick.x = MathUtils.clamp(this.stick.x, -1F, 1F);
                this.stick.y = MathUtils.clamp(this.stick.y, -1F, 1F);
            }
        }

        this.lastMouse.set(x, y);
    }

    public static void togglePointer(boolean disable)
    {
        Window.setCursorHidden(POINTER, disable);
    }
}
