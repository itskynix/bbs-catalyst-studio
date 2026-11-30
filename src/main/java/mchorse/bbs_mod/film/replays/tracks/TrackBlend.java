package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.KeyframeSegment;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

public class TrackBlend
{
    public static Object value(KeyframeChannel channel, Object current, KeyframeSegment segment, float blend)
    {
        if (blend >= 1F)
        {
            return segment.createInterpolated();
        }

        IKeyframeFactory factory = channel.getFactory();
        Object from = factory.copy(current);
        Object to = factory.copy(segment.createInterpolated());

        return factory.copy(factory.interpolate(from, from, to, to, Interpolations.LINEAR, blend));
    }
}
