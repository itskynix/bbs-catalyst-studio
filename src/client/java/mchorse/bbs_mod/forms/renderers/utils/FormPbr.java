package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.forms.effects.GlintCompositor;
import mchorse.bbs_mod.forms.effects.TextureTransitionCompositor;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.forms.forms.utils.FormMaterial;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.iris.IrisUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

public class FormPbr
{
    private static final Map<ModelForm, Map<String, String>> VARIANT_KEYS = new WeakHashMap<>();

    public static Texture resolveAlbedo(ModelForm form, String material, Link link, Texture texture)
    {
        if (form != null && texture != null && GlintCompositor.isActive(form))
        {
            return GlintCompositor.apply(texture);
        }

        if (form != null && texture != null && !form.effects.isEmpty())
        {
            Texture transitioned = TextureTransitionCompositor.apply(form, mchorse.bbs_mod.forms.renderers.ModelFormRenderer.getModel(form), material, texture);

            if (transitioned != texture)
            {
                return transitioned;
            }
        }

        if (form == null || link == null || texture == null || !BBSRendering.isIrisShadersEnabled())
        {
            return texture;
        }

        String materialKey = material == null ? "" : material;
        float[] sliders = sliders(form, materialKey);

        if (sliders == null && !materialKey.isEmpty())
        {
            materialKey = "";
            sliders = sliders(form, materialKey);
        }

        if (sliders == null)
        {
            return texture;
        }

        float smoothness = sliders[0];
        float metallic = sliders[1];
        float sss = sliders[2];
        float emission = sliders[3];
        float relief = sliders[4];

        Map<String, String> byMaterial = VARIANT_KEYS.get(form);

        if (byMaterial == null)
        {
            byMaterial = new HashMap<>();
            VARIANT_KEYS.put(form, byMaterial);
        }

        String variantKey = byMaterial.get(materialKey);

        if (variantKey == null)
        {
            variantKey = "pbr:" + materialKey + ":" + System.identityHashCode(form);
            byMaterial.put(materialKey, variantKey);
        }

        Texture variant = BBSModClient.getTextures().getVariant(link, variantKey);

        if (variant == null || variant == BBSModClient.getTextures().getError())
        {
            return texture;
        }

        IrisUtils.trackPbrVariant(variant, link, smoothness, metallic, sss, emission, relief);

        return variant;
    }

    private static float[] sliders(ModelForm form, String material)
    {
        FormMaterial formMaterial = form.materials.getMaterial(material);
        float[] values = {
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_SMOOTHNESS),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_METALLIC),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_SSS),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_PIXEL_EMISSION),
            effective(form, material, formMaterial, TrackId.MATERIAL_PROP_RELIEF)
        };

        for (float value : values)
        {
            if (value > 0F)
            {
                return values;
            }
        }

        return null;
    }

    private static float effective(ModelForm form, String material, FormMaterial formMaterial, String property)
    {
        float staticValue = 0F;

        if (formMaterial != null)
        {
            staticValue = switch (property)
            {
                case TrackId.MATERIAL_PROP_SMOOTHNESS -> formMaterial.smoothness.get();
                case TrackId.MATERIAL_PROP_METALLIC -> formMaterial.metallic.get();
                case TrackId.MATERIAL_PROP_SSS -> formMaterial.sss.get();
                case TrackId.MATERIAL_PROP_PIXEL_EMISSION -> formMaterial.pixelEmission.get();
                case TrackId.MATERIAL_PROP_RELIEF -> formMaterial.relief.get();
                default -> 0F;
            };
        }

        return FormMaterialLevels.pbrSlider(form, material, property, staticValue);
    }
}
