package mchorse.bbs_mod.graphics.lights;

import mchorse.bbs_mod.forms.forms.LightForm;
import org.joml.Matrix4f;

public class PointLight extends Light
{
    public PointLight(LightForm form, Matrix4f transform)
    {
        super(LightType.POINT, form, transform);
    }
}
