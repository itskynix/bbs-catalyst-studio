package mchorse.bbs_mod.settings.values.core;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.utils.pose.BoneMask;

public class ValueBoneMask extends BaseValueBasic<BoneMask>
{
    public ValueBoneMask(String id)
    {
        super(id, new BoneMask());
    }

    @Override
    public BaseType toData()
    {
        return this.value.toData();
    }

    @Override
    public void fromData(BaseType data)
    {
        BoneMask mask = new BoneMask();

        if (data instanceof MapType map)
        {
            mask.fromData(map);
        }

        this.value = mask;
    }

    @Override
    protected BoneMask copyValue(BoneMask value)
    {
        return value == null ? null : value.copy();
    }
}
