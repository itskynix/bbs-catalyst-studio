package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.utils.clips.TimeWarpMap;

public final class SceneTime
{
    private SceneTime()
    {}

    public static float of(Replay replay, int tick, float transition)
    {
        TimeWarpMap warp = warpOf(replay);

        if (!warp.isActive())
        {
            return replay.getTick(tick) + transition;
        }

        return replay.getTime(warp.sourceTime(tick + transition));
    }

    public static TimeWarpMap warpOf(Replay replay)
    {
        Film film = filmOf(replay);

        if (film == null || recording())
        {
            return TimeWarpMap.IDENTITY;
        }

        return film.camera.getTimeWarp();
    }

    private static Film filmOf(Replay replay)
    {
        BaseValue value = replay;

        while (value != null)
        {
            if (value instanceof Film film)
            {
                return film;
            }

            value = value.getParent();
        }

        return null;
    }

    private static boolean recording()
    {
        if (BBSModClient.getFilms().getRecorder() != null)
        {
            return true;
        }

        UIDashboard dashboard = BBSModClient.getDashboardIfCreated();
        UIFilmPanel panel = dashboard == null ? null : dashboard.getPanel(UIFilmPanel.class);

        return panel != null && panel.isRecording();
    }
}
