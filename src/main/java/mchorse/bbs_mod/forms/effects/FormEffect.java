package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public abstract class FormEffect extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled", true);
    public final ValueFloat power = new ValueFloat("power", 1F, 0F, 1F);
    public final FormDriver driver = new FormDriver("driver");

    public FormEffect(String id)
    {
        super(id);

        this.add(this.enabled);
        this.add(this.power);
        this.add(this.driver);
    }

    private float strength = Float.NaN;

    public abstract String getType();

    public void setStrength(float strength)
    {
        this.strength = strength;
    }

    public float getStrength()
    {
        return Float.isNaN(this.strength) ? this.power.get() : this.strength;
    }

    public boolean isActive()
    {
        return this.enabled.get() && this.power.get() > 0.0001F;
    }

    public FormEffects getStack()
    {
        return this.getParent() instanceof FormEffects effects ? effects : null;
    }
}
