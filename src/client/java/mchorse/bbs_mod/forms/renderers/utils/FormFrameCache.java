package mchorse.bbs_mod.forms.renderers.utils;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;

import java.util.IdentityHashMap;
import java.util.Map;

public final class FormFrameCache
{
    private final Map<Form, Entry> entries = new IdentityHashMap<>();

    public static MatrixCache collect(FormFrameCache cache, Form form, IEntity entity, float transition)
    {
        if (cache == null)
        {
            return RenderFrame.collect(form, entity, transition);
        }

        return cache.collect(form, entity, transition);
    }

    public MatrixCache collect(Form form, IEntity entity, float transition)
    {
        Entry entry = this.entries.get(form);

        if (entry != null && entry.entity == entity && Float.compare(entry.transition, transition) == 0)
        {
            return entry.matrices;
        }

        MatrixCache matrices = RenderFrame.collect(form, entity, transition);

        this.entries.put(form, new Entry(entity, transition, matrices));

        return matrices;
    }

    private record Entry(IEntity entity, float transition, MatrixCache matrices)
    {}
}
