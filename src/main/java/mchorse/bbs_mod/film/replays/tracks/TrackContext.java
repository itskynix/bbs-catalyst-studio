package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.forms.forms.Form;

public record TrackContext(Form root, float transition, AnchorResolver anchors, boolean solvers)
{
    public static TrackContext of(Form root)
    {
        return new TrackContext(root, 0F, null, false);
    }

    public static TrackContext frame(Form root, float transition, AnchorResolver anchors)
    {
        return new TrackContext(root, transition, anchors, true);
    }
}
