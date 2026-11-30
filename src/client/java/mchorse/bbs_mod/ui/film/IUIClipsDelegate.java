package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.Camera;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.function.Consumer;

public interface IUIClipsDelegate extends ICursor
{
    public Film getFilm();

    public Camera getCamera();

    public Clip getClip();

    public default String getClipDisplayName(Clip clip)
    {
        return clip != null ? clip.title.get() : "";
    }

    public void pickClip(Clip clip);

    public default boolean openClipEditor(Clip clip)
    {
        return false;
    }

    public default boolean pickActors()
    {
        return true;
    }

    public default void clipCreated(Clip clip)
    {}

    public default UIClips getClipsTimeline()
    {
        return null;
    }

    public default int getTimelineDuration(mchorse.bbs_mod.utils.clips.Clips clips)
    {
        return clips == null ? 0 : clips.calculateDuration();
    }

    public default String formatCursorLabel(float cursor, int duration)
    {
        return mchorse.bbs_mod.camera.utils.TimeUtils.formatCursorTime(cursor) + "/" + mchorse.bbs_mod.camera.utils.TimeUtils.formatTime(duration);
    }

    public void setFlight(boolean flight);

    public boolean isFlying();

    public boolean isRunning();

    public void togglePlayback();

    public default void stopPlaybackOnScrub()
    {
        if (BBSSettings.editorStopPlaybackOnScrub.get() && this.isRunning())
        {
            this.togglePlayback();
        }
    }

    public boolean canUseKeybinds();

    public void fillData();

    public void embedView(UIElement element);

    public void markLastUndoNoMerging();

    public void editMultiple(ValueInt property, int value);

    public <T extends BaseValue> void editMultiple(T property, Consumer<T> consumer);
}