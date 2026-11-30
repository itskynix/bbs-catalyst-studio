package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories.UIKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;

public class RegisterKeyframeEditorsEvent
{
    public <T> void register(IKeyframeFactory<T> factory, UIKeyframeFactory.IUIKeyframeFactoryFactory<T> editor)
    {
        UIKeyframeFactory.register(factory, editor);
    }

    public <T> void registerProperty(String property, UIKeyframeFactory.IUIKeyframeFactoryFactory<T> editor)
    {
        UIKeyframeFactory.registerProperty(property, editor);
    }
}
