package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.core.ValuePose;

public interface IPosedForm
{
    public ValuePose getPose();

    public ValuePose getPoseOverlay();

    public boolean hasBoneTracks();
}
