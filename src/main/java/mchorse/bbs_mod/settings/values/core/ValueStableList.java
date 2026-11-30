package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.settings.values.base.BaseValue;

public abstract class ValueStableList <T extends BaseValue> extends ValueList<T>
{
    public ValueStableList(String id)
    {
        super(id);
    }

    @Override
    public void add(T value)
    {
        this.ensureId(value);
        super.add(value);
    }

    @Override
    public void add(int index, T value)
    {
        this.ensureId(value);
        super.add(index, value);
    }

    private void ensureId(T value)
    {
        if (!StableIds.isStableId(value.getId()) || this.get(value.getId()) != null)
        {
            String id;

            do
            {
                id = StableIds.generate();
            }
            while (this.get(id) != null);

            value.setId(id);
        }
    }

    @Override
    public void sync()
    {
        throw new UnsupportedOperationException("A stable-id list must never be renumbered by position");
    }

    @Override
    public BaseType toData()
    {
        ListType list = new ListType();

        for (T value : this.getAllTyped())
        {
            BaseType data = value.toData();

            if (data.isMap())
            {
                data.asMap().putString(StableIds.KEY, value.getId());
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
            T value = this.create("");

            value.fromData(item);

            if (item.isMap())
            {
                value.setId(item.asMap().getString(StableIds.KEY));
            }

            this.add(value);
        }
    }
}
