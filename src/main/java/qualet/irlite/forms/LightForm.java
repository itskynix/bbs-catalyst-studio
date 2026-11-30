package qualet.irlite.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.colors.Color;

import java.util.HashSet;
import java.util.Set;

public abstract class LightForm extends Form
{
    private final Set<String> lightValues = new HashSet<>();

    public final LightEffects effects = new LightEffects();

    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueFloat intensity = new ValueFloat("intensity", 1F, 0F, 20F);
    public final ValueFloat beamStrength = new ValueFloat("beam_strength", 1F, 0F, 50F);
    public final ValueFloat anisotropy = new ValueFloat("anisotropy", 0.4F, -0.95F, 0.95F);
    public final ValueFloat vlDensity = new ValueFloat("vl_density", 0.05F, 0.005F, 0.5F);
    public final ValueFloat bulbSize = new ValueFloat("bulb_size", 0F, 0F, 2F);
    public final ValueBoolean entitiesOnly = new ValueBoolean("entities_only", false);
    public final ValueBoolean blocksOnly = new ValueBoolean("blocks_only", false);
    public final ValueBoolean shadows = new ValueBoolean("shadows", true);

    protected LightForm()
    {
        this.addLightValue(this.color);
        this.addLightValue(this.intensity);
    }

    protected final void addCommonLightValues()
    {
        this.addLightValue(this.beamStrength);
        this.addLightValue(this.anisotropy);
        this.addLightValue(this.vlDensity);
        this.addLightValue(this.bulbSize);
        this.addLightValue(this.entitiesOnly);
        this.addLightValue(this.blocksOnly);
        this.addLightValue(this.shadows);

        for (BaseValue value : this.effects.getAll())
        {
            this.addLightValue(value);
        }
    }

    protected final void addLightValue(BaseValue value)
    {
        this.add(value);
        this.lightValues.add(value.getId());
    }

    private transient Object renderCache;

    public final Object renderCache()
    {
        return this.renderCache;
    }

    public final void setRenderCache(Object cache)
    {
        this.renderCache = cache;
    }

    public final boolean isLightTrack(BaseValue value)
    {
        return value != null && value.getParent() == this && value.isVisible() && this.lightValues.contains(value.getId());
    }
}
