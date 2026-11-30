package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.factory.IUnknownType;

public class UnknownForm extends Form implements IUnknownType
{
    private final Link type;

    private MapType raw = new MapType();

    public UnknownForm(Link type)
    {
        super();

        this.type = type;

        for (BaseValue value : this.getAll())
        {
            value.invisible();
        }
    }

    @Override
    public Link getUnknownType()
    {
        return this.type;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data instanceof MapType map)
        {
            this.raw = (MapType) map.copy();
        }

        super.fromData(data);
    }

    @Override
    public BaseType toData()
    {
        return this.raw.copy();
    }
}
