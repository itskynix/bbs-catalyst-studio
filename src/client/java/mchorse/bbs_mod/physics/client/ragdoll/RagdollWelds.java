package mchorse.bbs_mod.physics.client.ragdoll;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RagdollWelds
{
    private RagdollWelds()
    {}

    public static boolean isBonePiece(CollisionCollector.Piece piece, String formPath)
    {
        return !piece.path().equals(formPath) && piece.path().equals(StringUtils.combinePaths(formPath, piece.label()));
    }

    public static Map<String, String> resolve(FormRagdoll config, List<CollisionCollector.Piece> pieces, String formPath, ModelForm form)
    {
        ModelInstance instance = form == null ? null : ModelFormRenderer.getModel(form);

        return resolve(config, pieces, formPath, instance != null && instance.model instanceof Model cubic ? cubic : null);
    }

    public static Map<String, String> resolve(FormRagdoll config, List<CollisionCollector.Piece> pieces, String formPath, Model model)
    {
        if (model == null || pieces == null || pieces.isEmpty())
        {
            return Collections.emptyMap();
        }

        Set<String> marked = new LinkedHashSet<>();

        for (CollisionCollector.Piece piece : pieces)
        {
            if (isBonePiece(piece, formPath))
            {
                marked.add(piece.label());
            }
        }

        Map<String, String> welds = new LinkedHashMap<>();

        for (String bone : marked)
        {
            if (config.isPart(bone))
            {
                continue;
            }

            String owner = nearestPart(model.getGroup(bone), marked, config);

            if (owner != null)
            {
                welds.put(bone, owner);
            }
        }

        return welds;
    }

    private static String nearestPart(ModelGroup group, Set<String> marked, FormRagdoll config)
    {
        ModelGroup parent = group == null ? null : group.parent;

        while (parent != null)
        {
            if (marked.contains(parent.id) && config.isPart(parent.id))
            {
                return parent.id;
            }

            parent = parent.parent;
        }

        return null;
    }
}
