package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;

public class FormColorBlend
{
    public static void blend(Color base, Color overlay)
    {
        if (base == null || overlay == null)
        {
            return;
        }

        base.r *= MathUtils.clamp(overlay.r, 0F, 1F);
        base.g *= MathUtils.clamp(overlay.g, 0F, 1F);
        base.b *= MathUtils.clamp(overlay.b, 0F, 1F);
        base.a *= MathUtils.clamp(overlay.a, 0F, 1F);
    }
}
