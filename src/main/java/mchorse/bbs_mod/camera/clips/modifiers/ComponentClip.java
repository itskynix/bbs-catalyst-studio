package mchorse.bbs_mod.camera.clips.modifiers;

import mchorse.bbs_mod.camera.clips.CameraClip;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public abstract class ComponentClip extends CameraClip
{
    public final ValueInt active = new ValueInt("active", 0, 0, 0b11111111);

    public ComponentClip()
    {
        super();

        this.add(this.active);
    }

    public boolean isActive(int bit)
    {
        return (this.active.get() >> bit & 1) == 1;
    }
}