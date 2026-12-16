package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.colors.Color;

public class GlintEffect extends FormEffect
{
    public static final String TYPE = "glint";

    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueColor color = new ValueColor("color", new Color(0.55F, 0.3F, 1F));
    public final ValueFloat strength = new ValueFloat("strength", 1F, 0F, 2F);
    public final ValueFloat speed = new ValueFloat("speed", 1F, -8F, 8F);
    public final ValueFloat scale = new ValueFloat("scale", 1F, 0.1F, 8F);
    public final ValueFloat angle = new ValueFloat("angle", 30F, -180F, 180F);
    public final ValueFloat phase = new ValueFloat("phase", 0F, 0F, 1F);
    public final ValueBoolean rainbow = new ValueBoolean("rainbow", false);
    public final ValueFloat cycle = new ValueFloat("cycle", 0.5F, 0F, 8F);
    public final ValueBoolean filmTime = new ValueBoolean("filmTime", true);

    private float time;

    public GlintEffect(String id)
    {
        super(id);

        this.add(this.texture);
        this.add(this.color);
        this.add(this.strength);
        this.add(this.speed);
        this.add(this.scale);
        this.add(this.angle);
        this.add(this.phase);
        this.add(this.rainbow);
        this.add(this.cycle);
        this.add(this.filmTime);
    }

    @Override
    public String getType()
    {
        return TYPE;
    }

    public void setTime(float time)
    {
        this.time = time;
    }

    public float getTime()
    {
        return this.time;
    }
}
