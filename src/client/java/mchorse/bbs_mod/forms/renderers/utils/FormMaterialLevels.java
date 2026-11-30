package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.FormMaterial;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.Map;

public class FormMaterialLevels
{
    public static boolean materialVisible(ModelForm form, String material)
    {
        if (form == null || material == null || material.isEmpty())
        {
            return true;
        }

        Boolean override = form.materialVisibilityOverrides.get(material);

        if (override != null)
        {
            return override;
        }

        FormMaterial formMaterial = form.materials.getMaterial(material);

        return formMaterial == null || formMaterial.visible.get();
    }

    public static Color materialColor(ModelForm form, String material)
    {
        if (material == null || material.isEmpty())
        {
            return null;
        }

        Color override = form.materialColorOverrides.get(material);

        if (override != null)
        {
            return override;
        }

        FormMaterial formMaterial = form.materials.getMaterial(material);

        return formMaterial == null ? null : formMaterial.color.get();
    }

    public static float materialGlow(ModelForm form, String material)
    {
        if (material == null || material.isEmpty())
        {
            return 0F;
        }

        Float override = form.materialLightingOverrides.get(material);

        if (override != null)
        {
            return 1F - MathUtils.clamp(override, 0F, 1F);
        }

        FormMaterial formMaterial = form.materials.getMaterial(material);

        if (formMaterial == null)
        {
            return 0F;
        }

        return 1F - MathUtils.clamp(formMaterial.lighting.get(), 0F, 1F);
    }

    public static int materialCulling(ModelForm form, String material)
    {
        if (material == null || material.isEmpty())
        {
            return FormMaterial.CULLING_MODEL;
        }

        Integer override = form.materialCullingOverrides.get(material);

        if (override != null)
        {
            return override;
        }

        FormMaterial formMaterial = form.materials.getMaterial(material);

        return formMaterial == null ? FormMaterial.CULLING_MODEL : formMaterial.culling.get();
    }

    public static float pbrSlider(ModelForm form, String material, String property, float staticValue)
    {
        Map<String, Float> sliders = form.materialPbrOverrides.get(material == null ? "" : material);
        Float override = sliders == null ? null : sliders.get(property);

        return override != null ? override : staticValue;
    }
}
