package mchorse.bbs_mod.graphics.lights;

import mchorse.bbs_mod.forms.forms.LightForm;
import org.joml.Matrix4f;

public class SpotLight extends Light
{
    public final float coneAngle;

    public SpotLight(LightForm form, Matrix4f transform)
    {
        super(LightType.SPOT, form, transform);

        this.coneAngle = (float) Math.toRadians(form.spotAngle.get());
    }
}
