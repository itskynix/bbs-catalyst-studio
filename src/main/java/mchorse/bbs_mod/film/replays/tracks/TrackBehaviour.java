package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

public interface TrackBehaviour
{
    public default IKeyframeFactory factory(TrackId track)
    {
        return null;
    }

    public void apply(TrackContext context, TrackId track, KeyframeChannel channel, float tick, float blend);

    public default void reset(Form root, TrackId track)
    {}

    public default void clear(ModelForm form)
    {}
}
