package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.colors.Color;

public class GlowEffect extends FormEffect
{
    public static final String TYPE = "glow";

    public final ValueColor color = new ValueColor("color", new Color(0.4F, 0.8F, 1F));
    public final ValueFloat intensity = new ValueFloat("intensity", 1F, 0F, 4F);
    public final ValueFloat radius = new ValueFloat("radius", 24F, 0F, 128F);
    public final ValueFloat mix = new ValueFloat("mix", 0F, 0F, 1F);

    public GlowEffect(String id)
    {
        super(id);

        this.add(this.color);
        this.add(this.intensity);
        this.add(this.radius);
        this.add(this.mix);
    }

    @Override
    public String getType()
    {
        return TYPE;
    }
}
