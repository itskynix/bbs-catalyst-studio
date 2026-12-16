package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

public class UnknownFormEffect extends FormEffect
{
    private final String type;
    private MapType raw = new MapType();

    public UnknownFormEffect(String id, String type)
    {
        super(id);

        this.type = type;
    }

    @Override
    public String getType()
    {
        return this.type;
    }

    @Override
    public boolean isActive()
    {
        return false;
    }

    @Override
    public void fromData(BaseType data)
    {
        super.fromData(data);

        if (data instanceof MapType map)
        {
            this.raw = (MapType) map.copy();
        }
    }

    @Override
    public BaseType toData()
    {
        return this.raw.copy();
    }
}
