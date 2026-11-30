package mchorse.bbs_mod.ui.utils;

public abstract class DragGesture
{
    public static final int THRESHOLD = 4;

    private boolean pressed;
    private boolean active;
    protected int startX;
    protected int startY;

    protected void press(int x, int y)
    {
        this.pressed = true;
        this.active = false;
        this.startX = x;
        this.startY = y;
    }

    public void reset()
    {
        this.pressed = false;
        this.active = false;
    }

    public boolean isPressed()
    {
        return this.pressed;
    }

    public boolean isActive()
    {
        return this.active;
    }

    public boolean update(int x, int y)
    {
        if (this.pressed && !this.active)
        {
            this.active = Math.abs(x - this.startX) >= THRESHOLD || Math.abs(y - this.startY) >= THRESHOLD;
        }

        return this.active;
    }
}
