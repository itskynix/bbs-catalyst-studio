package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.render.vao.ModelVAO;
import mchorse.bbs_mod.forms.forms.ModelForm;
import net.minecraft.client.util.math.MatrixStack;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

public class LatticeBake
{
    private static final int FORMS = 6;

    private static final Map<ModelForm, Baked> CACHE = new LinkedHashMap<>(8, 0.75F, true)
    {
        @Override
        protected boolean removeEldestEntry(Map.Entry<ModelForm, Baked> eldest)
        {
            if (this.size() > FORMS)
            {
                eldest.getValue().free();

                return true;
            }

            return false;
        }
    };

    private static class Baked
    {
        public Object model;
        public long key;
        public Map<ModelGroup, Map<String, ModelVAO>> vaos = new HashMap<>();

        public void free()
        {
            for (Map<String, ModelVAO> group : this.vaos.values())
            {
                for (ModelVAO vao : group.values())
                {
                    vao.delete();
                }
            }

            this.vaos.clear();
        }
    }

    public static Map<ModelGroup, Map<String, ModelVAO>> get(ModelForm form, ModelInstance instance, LatticeDeform deform)
    {
        if (!(instance.model instanceof Model model))
        {
            return null;
        }

        Baked entry = CACHE.get(form);

        if (entry != null && entry.model == model && entry.key == deform.key())
        {
            return entry.vaos;
        }

        if (entry != null)
        {
            entry.free();
        }
        else
        {
            entry = new Baked();
            CACHE.put(form, entry);
        }

        entry.model = model;
        entry.key = deform.key();
        entry.vaos = new HashMap<>();

        CubicRenderer.processRenderModel(new CubicVAOBuilderRenderer(entry.vaos, deform), null, new MatrixStack(), model);

        return entry.vaos;
    }
}
