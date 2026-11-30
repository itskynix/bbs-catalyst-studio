package mchorse.bbs_mod.cubic.model.config;

import mchorse.bbs_mod.cubic.model.ArmorSlot;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.core.ValueTransform;
import mchorse.bbs_mod.utils.pose.Transform;

public class ArmorSlotValue extends ValueGroup
{
    public final ValueString group = new ValueString("group", "");
    public final ValueTransform transform = new ValueTransform("transform", new Transform());

    public ArmorSlotValue(String id)
    {
        super(id);

        this.add(this.group);
        this.add(this.transform);
    }

    public boolean isActive()
    {
        return !this.group.get().trim().isEmpty();
    }

    public ArmorSlot toSlot()
    {
        ArmorSlot slot = new ArmorSlot();

        slot.group = this.group.get();
        slot.transform.copy(this.transform.get());

        return slot;
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        if (value == this.transform)
        {
            return !this.transform.get().isDefault();
        }

        return super.canPersist(value);
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data.isString())
        {
            this.group.set(data.asString());
            this.transform.get().identity();

            return;
        }

        super.fromData(data);

        this.transform.get().toRad();
    }

    @Override
    public BaseType toData()
    {
        Transform transform = this.transform.get();

        transform.toDeg();

        BaseType data = super.toData();

        transform.toRad();

        return data;
    }
}
