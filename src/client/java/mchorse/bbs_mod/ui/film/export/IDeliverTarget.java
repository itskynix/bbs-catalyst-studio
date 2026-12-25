package mchorse.bbs_mod.ui.film.export;

import mchorse.bbs_mod.camera.clips.misc.AudioClip;
import mchorse.bbs_mod.camera.export.RenderJob;
import mchorse.bbs_mod.camera.export.VideoExportProfile;
import mchorse.bbs_mod.film.VideoExportSession;

import java.util.Collections;
import java.util.List;

public interface IDeliverTarget
{
    String getDeliverName();

    int getDeliverDuration();

    default int[] getDeliverRange()
    {
        return null;
    }

    default List<AudioClip> getDeliverAudio()
    {
        return Collections.emptyList();
    }

    boolean startDeliver(VideoExportProfile profile, String filename, int width, int height, RenderJob job, VideoExportSession.FinishedListener finished);
}
