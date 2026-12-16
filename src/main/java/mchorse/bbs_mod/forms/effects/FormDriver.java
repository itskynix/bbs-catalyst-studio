package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class FormDriver extends ValueGroup
{
    public static final int NONE = 0;
    public static final int SPEED = 1;
    public static final int DISTANCE = 2;

    public static final int SOURCES = 3;

    public final ValueInt source = new ValueInt("source", NONE, 0, SOURCES - 1);
    public final ValueFloat range = new ValueFloat("range", 5F, 0.1F, 256F);
    public final ValueFloat gain = new ValueFloat("gain", 1F, 0F, 16F);
    public final ValueFloat bias = new ValueFloat("bias", 0F, -1F, 1F);
    public final ValueBoolean invert = new ValueBoolean("invert", false);

    public FormDriver(String id)
    {
        super(id);

        this.add(this.source);
        this.add(this.range);
        this.add(this.gain);
        this.add(this.bias);
        this.add(this.invert);
    }

    public boolean isActive()
    {
        return this.source.get() != NONE;
    }

    public float shape(float raw)
    {
        float value = this.invert.get() ? 1F - raw : raw;

        return Math.max(0F, Math.min(1F, value * this.gain.get() + this.bias.get()));
    }
}
