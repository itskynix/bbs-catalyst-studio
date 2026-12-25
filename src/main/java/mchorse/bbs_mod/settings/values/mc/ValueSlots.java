package mchorse.bbs_mod.settings.values.mc;

import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class ValueSlots extends BaseKeyframeFactoryValue<PovSlotSet>
{
    public ValueSlots(String id)
    {
        super(id, KeyframeFactories.POV_SLOTS, PovSlotSet.EMPTY);
    }
}
