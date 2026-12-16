package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.StableIds;
import mchorse.bbs_mod.settings.values.core.ValueStableList;

public class FormEffects extends ValueStableList<FormEffect>
{
    public static final String TYPE_KEY = "type";

    public FormEffects(String id)
    {
        super(id);
    }

    public Form getOwner()
    {
        return this.parent instanceof Form form ? form : null;
    }

    public boolean isEmpty()
    {
        return this.list.isEmpty();
    }

    public FormEffect addEffect(String type)
    {
        FormEffect effect = FormEffectTypes.create(type, "");

        this.preNotify();
        this.add(effect);
        this.postNotify();

        return effect;
    }

    public void removeEffect(FormEffect effect)
    {
        this.preNotify();
        this.list.remove(effect);
        this.postNotify();
    }

    public void moveEffect(FormEffect effect, int index)
    {
        this.preNotify();

        if (this.list.remove(effect))
        {
            this.list.add(Math.max(0, Math.min(this.list.size(), index)), effect);
        }

        this.postNotify();
    }

    public <T extends FormEffect> java.util.List<T> active(Class<T> type)
    {
        java.util.List<T> result = new java.util.ArrayList<>();

        for (FormEffect effect : this.list)
        {
            if (type.isInstance(effect) && effect.isActive())
            {
                result.add(type.cast(effect));
            }
        }

        return result;
    }

    @Override
    protected FormEffect create(String id)
    {
        return new UnknownFormEffect(id, "");
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        this.fromData(group.toData());
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (FormEffect effect : this.list)
        {
            BaseType data = effect.toData();

            if (data.isMap())
            {
                data.asMap().putString(StableIds.KEY, effect.getId());
                data.asMap().putString(TYPE_KEY, effect.getType());
            }

            list.add(data);
        }

        return list;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.list.clear();

        if (!data.isList())
        {
            return;
        }

        for (BaseType item : data.asList())
        {
            if (!item.isMap())
            {
                continue;
            }

            MapType map = item.asMap();
            FormEffect effect = FormEffectTypes.create(map.getString(TYPE_KEY), map.getString(StableIds.KEY));

            effect.fromData(map);
            effect.setId(map.getString(StableIds.KEY));
            this.add(effect);
        }
    }
}
