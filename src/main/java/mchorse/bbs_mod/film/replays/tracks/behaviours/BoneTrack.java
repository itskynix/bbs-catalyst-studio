package mchorse.bbs_mod.film.replays.tracks.behaviours;

import mchorse.bbs_mod.film.replays.tracks.TrackBehaviour;
import mchorse.bbs_mod.film.replays.tracks.TrackBlend;
import mchorse.bbs_mod.film.replays.tracks.TrackContext;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.IPosedForm;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;

public class BoneTrack implements TrackBehaviour
{
    @Override
    public IKeyframeFactory factory(TrackId track)
    {
        return KeyframeFactories.POSE_TRANSFORM;
    }

    @Override
    public void apply(TrackContext context, TrackId track, KeyframeChannel channel, float tick, float blend)
    {
        if (!(FormUtils.getForm(context.root(), track.formPath()) instanceof IPosedForm posedForm))
        {
            return;
        }

        KeyframeSegment segment = channel.find(tick);

        if (segment == null)
        {
            return;
        }

        if (posedForm.getPose().getRuntimeValue() == null)
        {
            posedForm.getPose().setRuntimeValue(posedForm.getPose().getOriginalValue().copy());
        }

        PoseTransform transform = posedForm.getPose().get().getOrCreate(track.subject());

        transform.add((Transform) TrackBlend.value(channel, new PoseTransform(), segment, blend));
    }
}
