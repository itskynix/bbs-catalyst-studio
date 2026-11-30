package mchorse.bbs_mod.api.client.render;

import mchorse.bbs_mod.forms.renderers.FormRenderer;

public final class RenderAttachment<T>
{
    public T get(FormRenderer<?> renderer)
    {
        return renderer.getAttachment(this);
    }

    public void set(FormRenderer<?> renderer, T value)
    {
        renderer.setAttachment(this, value);
    }

    public void remove(FormRenderer<?> renderer)
    {
        renderer.setAttachment(this, null);
    }
}
