package mchorse.bbs_mod.dev;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import net.minecraft.client.gui.DrawContext;

public final class DevOverlay
{
    private DevOverlay()
    {}

    public static boolean isCapturing()
    {
        try
        {
            if (BBSModClient.getVideoRecorder().isRecording())
            {
                return true;
            }

            UIDashboard dashboard = BBSModClient.getDashboardIfCreated();

            return dashboard != null
                && dashboard.getPanels().panel instanceof UIFilmPanel film
                && film.recorder != null
                && (film.recorder.isExporting() || film.recorder.isRecording());
        }
        catch (Throwable e)
        {
            return false;
        }
    }

    public static void render(DrawContext context)
    {
        if (isCapturing())
        {
            return;
        }

        DevStageBadge.render(context);
        DevTelemetryHud.render(context);
    }
}
