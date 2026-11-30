package mchorse.bbs_mod.api.events;

import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;

public class RegisterKeyframeFactoriesEvent
{
    public void register(String key, IKeyframeFactory factory)
    {
        KeyframeFactories.FACTORIES.put(key, factory);
    }
}
