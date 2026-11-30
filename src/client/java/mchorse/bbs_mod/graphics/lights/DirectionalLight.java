package mchorse.bbs_mod.graphics.lights;

import mchorse.bbs_mod.forms.forms.LightForm;
import org.joml.Matrix4f;

public class DirectionalLight extends Light
{
    public DirectionalLight(LightForm form, Matrix4f transform)
    {
        super(LightType.DIRECTIONAL, form, transform);
    }
}
