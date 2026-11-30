package mchorse.bbs_mod.physics.client.collision;

import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormBone;
import mchorse.bbs_mod.settings.values.base.BaseValue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class ChainBones
{
    private ChainBones()
    {}

    public static Set<String> of(Form form, Model model)
    {
        if (!(form instanceof ModelForm modelForm) || model == null)
        {
            return Collections.emptySet();
        }

        Set<String> bones = new HashSet<>();

        for (BaseValue value : modelForm.bones.getAll())
        {
            if (!(value instanceof FormBone bone) || !bone.hasPhysicsChain())
            {
                continue;
            }

            String start = bone.getId();

            bones.add(start);

            collectChain(model, start, bone.physicsEnd.get(), bones);
        }

        return bones;
    }

    private static void collectChain(Model model, String start, String end, Set<String> bones)
    {
        if (end == null || end.isEmpty())
        {
            return;
        }

        ModelGroup group = model.getGroup(end);

        while (group != null)
        {
            bones.add(group.id);

            if (group.id.equals(start))
            {
                return;
            }

            group = group.parent;
        }
    }
}
