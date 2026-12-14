package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.SlicePose;

public class ValueSlicePose extends BaseKeyframeFactoryValue<SlicePose>
{
    public ValueSlicePose(String id)
    {
        super(id, KeyframeFactories.SLICE_POSE, new SlicePose());
    }
}
