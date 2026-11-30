package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.camera.export.RenderJob;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.film.VideoExportSession;

public interface IDeliverTarget
{
    String getDeliverName();

    int getDeliverDuration();

    default int[] getDeliverRange()
    {
        return null;
    }

    boolean startDeliver(VideoExportProfile profile, String filename, int width, int height, RenderJob job, VideoExportSession.FinishedListener finished);
}
