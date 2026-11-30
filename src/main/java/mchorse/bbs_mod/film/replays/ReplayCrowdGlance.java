package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class ReplayCrowdGlance extends ValueGroup
{
    public final ValueBoolean enabled = new ValueBoolean("enabled", false);

    public final ValueString target = new ValueString("target", "");

    public final ValueFloat radius = new ValueFloat("radius", 6F, 0F, 1000F);

    public final ValueInt duration = new ValueInt("duration", 60, 1, 72000);

    public final ValueFloat maxNeckAngle = new ValueFloat("max_neck_angle", 75F, 0F, 180F);

    public final ValueInt blendTicks = new ValueInt("blend_ticks", 8, 1, 200);

    public final ValueInt cooldownTicks = new ValueInt("cooldown_ticks", 30, 0, 72000);

    public ReplayCrowdGlance(String id)
    {
        super(id);

        this.add(this.enabled);
        this.add(this.target);
        this.add(this.radius);
        this.add(this.duration);
        this.add(this.maxNeckAngle);
        this.add(this.blendTicks);
        this.add(this.cooldownTicks);
    }
}
