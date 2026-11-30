package qualet.irlite.forms;

import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public final class LightEffects extends ValueGroup
{
    public final ValueBoolean customVl = new ValueBoolean("custom_vl", false);
    public final ValueBoolean vlEnabled = new ValueBoolean("vl_enabled", true);
    public final ValueFloat vlIntensity = new ValueFloat("vl_intensity", 1F, 0F, 5F);
    public final ValueFloat vlMaxDist = new ValueFloat("vl_max_dist", 96F, 1F, 256F);
    public final ValueBoolean vlShadows = new ValueBoolean("vl_shadows", true);
    public final ValueFloat vlTipBoost = new ValueFloat("vl_tip_boost", 1.5F, 0F, 4F);
    public final ValueFloat vlTipRadius = new ValueFloat("vl_tip_radius", 1.5F, 0.01F, 4F);
    public final ValueBoolean vlNoise = new ValueBoolean("vl_noise", true);
    public final ValueFloat vlNoiseAmount = new ValueFloat("vl_noise_amount", 0.6F, 0F, 1F);
    public final ValueFloat vlNoiseScale = new ValueFloat("vl_noise_scale", 2F, 0.01F, 6F);
    public final ValueFloat vlNoiseSpeed = new ValueFloat("vl_noise_speed", 0.25F, 0F, 3F);
    public final ValueFloat vlNoiseMorph = new ValueFloat("vl_noise_morph", 0F, 0F, 3F);

    public final ValueBoolean customOutline = new ValueBoolean("custom_outline", false);
    public final ValueBoolean outline = new ValueBoolean("outline", true);
    public final ValueInt outlineTarget = new ValueInt("outline_target", 1, 0, 2);
    public final ValueFloat outlineStrength = new ValueFloat("outline_strength", 0.65F, 0F, 3F);
    public final ValueFloat outlinePixelSize = new ValueFloat("outline_pixel_size", 0F, 0F, 6F);
    public final ValueFloat outlineFresnel = new ValueFloat("outline_fresnel", 2.2F, 1F, 4F);
    public final ValueFloat outlineBack = new ValueFloat("outline_back", 1F, 0F, 2F);
    public final ValueBoolean outlineFront = new ValueBoolean("outline_front", false);
    public final ValueFloat outlineFrontStrength = new ValueFloat("outline_front_strength", 0.3F, 0F, 1.5F);
    public final ValueBoolean outlineGlow = new ValueBoolean("outline_glow", false);
    public final ValueFloat outlineGlowStrength = new ValueFloat("outline_glow_strength", 0.12F, 0F, 0.75F);

    public final ValueBoolean selectedReplays = new ValueBoolean("selected_replays", false);
    public final ValueReplaySelection outlineReplays = new ValueReplaySelection("outline_replays");
    public final ValueBoolean selectedLightReplays = new ValueBoolean("selected_light_replays", false);
    public final ValueReplaySelection lightReplays = new ValueReplaySelection("light_replays");

    public LightEffects()
    {
        super("effects");

        this.add(this.customVl);
        this.add(this.vlEnabled);
        this.add(this.vlIntensity);
        this.add(this.vlMaxDist);
        this.add(this.vlShadows);
        this.add(this.vlTipBoost);
        this.add(this.vlTipRadius);
        this.add(this.vlNoise);
        this.add(this.vlNoiseAmount);
        this.add(this.vlNoiseScale);
        this.add(this.vlNoiseSpeed);
        this.add(this.vlNoiseMorph);

        this.add(this.customOutline);
        this.add(this.outline);
        this.add(this.outlineTarget);
        this.add(this.outlineStrength);
        this.add(this.outlinePixelSize);
        this.add(this.outlineFresnel);
        this.add(this.outlineBack);
        this.add(this.outlineFront);
        this.add(this.outlineFrontStrength);
        this.add(this.outlineGlow);
        this.add(this.outlineGlowStrength);

        this.add(this.selectedReplays);
        this.add(this.outlineReplays);
        this.add(this.selectedLightReplays);
        this.add(this.lightReplays);

        for (BaseValue value : this.getAll())
        {
            if (value instanceof ValueBoolean || value == this.outlineTarget)
            {
                value.invisible();
            }
        }
    }

    public boolean isDefault()
    {
        return !this.customVl.get() && !this.customOutline.get()
            && !this.selectedReplays.get() && !this.selectedLightReplays.get();
    }
}
