package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;

public interface ICursor
{
    public int getCursor();

    public void setCursor(int tick);

    public default boolean isRunning()
    {
        return false;
    }

    public default float getTimelineCursor(float transition)
    {
        return this.isRunning() && BBSSettings.editorSnapToTicks.get() ? this.getCursor() : this.getCursor(transition);
    }

    public default float getCursor(float transition)
    {
        return this.getCursor();
    }

    public default void setCursor(float tick)
    {
        this.setCursor(Math.round(tick));
    }

    public default float getKeyframeCursor(float transition)
    {
        return BBSSettings.editorSnapToTicks.get() ? this.getCursor() : this.getCursor(transition);
    }
}
