package mchorse.bbs_mod.cubic.jem;

import mchorse.bbs_mod.utils.Ids;
import mchorse.bbs_mod.forms.renderers.mob.IBBSModelPart;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.render.entity.model.EntityModels;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class VanillaRigs
{
    private static final String MAIN = "main";

    private static final float Y_OFFSET = 24F;

    private static Map<String, CemHierarchy> rigs;

    public static synchronized CemHierarchy of(String entity)
    {
        if (rigs == null)
        {
            rigs = build();
        }

        return rigs.getOrDefault(entity, CemHierarchy.NONE);
    }

    public static synchronized void clear()
    {
        rigs = null;
    }

    private static Map<String, CemHierarchy> build()
    {
        Map<String, CemHierarchy> rigs = new HashMap<>();

        for (Map.Entry<EntityModelLayer, TexturedModelData> entry : EntityModels.getModels().entrySet())
        {
            EntityModelLayer layer = entry.getKey();

            if (!layer.getName().equals(MAIN))
            {
                continue;
            }

            Map<String, String> parents = new LinkedHashMap<>();
            Map<String, Vector3f> pivots = new LinkedHashMap<>();
            Map<String, Vector3f> offsets = new LinkedHashMap<>();

            try
            {
                collect(entry.getValue().createModel(), null, parents, pivots, offsets, CemPartNames.of(layer.getId().getPath()), new Vector3f());
            }
            catch (Exception e)
            {
                System.err.println("Vanilla rig of " + layer.getId() + " could not be read: " + e);

                continue;
            }

            if (!pivots.isEmpty())
            {
                rigs.put(layer.getId().getPath(), new CemHierarchy(parents, pivots, offsets));
            }
        }

        return rigs;
    }

    private static void collect(ModelPart part, String name, Map<String, String> parents, Map<String, Vector3f> pivots, Map<String, Vector3f> offsets, CemPartNames names, Vector3f origin)
    {
        for (Map.Entry<String, ModelPart> entry : IBBSModelPart.of(part).bbs$children().entrySet())
        {
            String child = entry.getKey();
            ModelPart childPart = entry.getValue();
            Vector3f absolute = new Vector3f(origin).add(childPart.pivotX, childPart.pivotY, childPart.pivotZ);
            Vector3f pivot = new Vector3f(-absolute.x, Y_OFFSET - absolute.y, absolute.z);
            Vector3f offset = new Vector3f(-childPart.pivotX, -childPart.pivotY, childPart.pivotZ);

            pivots.putIfAbsent(names.optifine(child), pivot);
            pivots.putIfAbsent(child, pivot);
            offsets.putIfAbsent(names.optifine(child), offset);
            offsets.putIfAbsent(child, offset);

            if (name != null)
            {
                parents.putIfAbsent(names.optifine(child), names.optifine(name));
                parents.putIfAbsent(child, name);
            }

            collect(childPart, child, parents, pivots, offsets, names, absolute);
        }
    }
}
