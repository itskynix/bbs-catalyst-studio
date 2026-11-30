package mchorse.bbs_mod.forms.renderers.mob;

import net.minecraft.client.render.entity.model.EntityModel;

import java.util.Map;
import java.util.WeakHashMap;

public class MobRigs
{
    private static final Map<EntityModel, MobRig> CACHE = new WeakHashMap<>();

    public static MobRig of(EntityModel model)
    {
        if (model == null)
        {
            return null;
        }

        return CACHE.computeIfAbsent(model, MobRig::new);
    }

    public static void clear()
    {
        CACHE.clear();
    }
}
