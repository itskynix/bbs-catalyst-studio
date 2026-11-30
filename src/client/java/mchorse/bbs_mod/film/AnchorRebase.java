package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import org.joml.Matrix4f;

import java.util.Map;

public class AnchorRebase
{
    public static boolean keepWorldTransform(Map<String, IEntity> entities, IEntity entity, Replay replay, float transition, Anchor from, Anchor to)
    {
        if (replay != null && replay.relative.get())
        {
            return false;
        }

        Anchor parent = to.copy();

        parent.transform.identity();

        Matrix4f world = FilmMatrices.getAnchorMatrix(entities, entity, replay, 0D, 0D, 0D, transition, from.copy());
        Matrix4f target = FilmMatrices.getAnchorMatrix(entities, entity, replay, 0D, 0D, 0D, transition, parent);

        if (world == null || target == null || Math.abs(target.determinant()) < 1E-9F)
        {
            return false;
        }

        to.transform.fromMatrix(target.invert().mul(world));

        return true;
    }
}
