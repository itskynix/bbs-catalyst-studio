package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.forms.forms.utils.Anchor;
import org.joml.Vector3f;

public interface AnchorResolver
{
    public Vector3f resolve(Anchor anchor, float transition);
}
