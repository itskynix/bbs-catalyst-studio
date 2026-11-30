package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;

public class FormMaterialValue
{
    public static class Result
    {
        public float r;
        public float g;
        public float b;
        public float glow;
        public int fill;
        public float value;
    }

    private static final Result RESULT = new Result();

    public static boolean applies(ModelForm form, String bone)
    {
        if (form == null || form.materialMode.get() == ModelForm.MATERIAL_OFF)
        {
            return false;
        }

        String target = form.materialTargetBone.get();

        return target == null || target.isEmpty() || target.equals(bone);
    }

    public static Result resolve(ModelForm form, String bone, float r, float g, float b)
    {
        if (!applies(form, bone))
        {
            return null;
        }

        float value = MathUtils.clamp(form.materialValue.get(), 0F, 1F);
        Color color = form.materialColor.get();
        Result result = RESULT;

        result.r = r;
        result.g = g;
        result.b = b;
        result.glow = 0F;
        result.fill = 0;
        result.value = value;

        switch (form.materialMode.get())
        {
            case ModelForm.MATERIAL_EMISSIVE ->
            {
                float boost = value * 2F;

                result.r = r * (1F + boost * color.r);
                result.g = g * (1F + boost * color.g);
                result.b = b * (1F + boost * color.b);
                result.glow = value;
            }
            case ModelForm.MATERIAL_FILL_VERTICAL -> result.fill = 1;
            case ModelForm.MATERIAL_FILL_HORIZONTAL -> result.fill = 2;
            case ModelForm.MATERIAL_COLOR ->
            {
                result.r = r + (color.r - r) * value;
                result.g = g + (color.g - g) * value;
                result.b = b + (color.b - b) * value;
            }
            default -> result = null;
        }

        return result;
    }

    public static void setMask(ShaderProgram program, int fill, float value, float[] bounds)
    {
        GlUniform uniform = program == null ? null : program.getUniform("MaterialMask");

        if (uniform == null)
        {
            return;
        }

        if (fill == 0)
        {
            uniform.set(0F, 1F, 0F, 1F);
        }
        else
        {
            boolean vertical = fill == 1;

            uniform.set((float) fill, value, vertical ? bounds[2] : bounds[0], vertical ? bounds[3] : bounds[1]);
        }
    }
}
