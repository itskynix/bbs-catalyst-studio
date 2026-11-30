package mchorse.bbs_mod.forms.forms.utils;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

import java.util.Map;

public class ValueBones extends ValueGroup
{
    public ValueBones(String id)
    {
        super(id);
    }

    public FormBone getBone(String name)
    {
        return this.get(name) instanceof FormBone bone ? bone : null;
    }

    public FormBone getOrCreate(String name)
    {
        FormBone bone = this.getBone(name);

        if (bone == null)
        {
            bone = new FormBone(name);

            this.preNotify();
            this.add(bone);
            this.postNotify();
        }

        return bone;
    }

    @Override
    public void fromData(BaseType data)
    {
        this.removeAll();

        if (!data.isMap())
        {
            return;
        }

        for (Map.Entry<String, BaseType> entry : data.asMap())
        {
            FormBone bone = new FormBone(entry.getKey());

            this.add(bone);
            bone.fromData(entry.getValue());
        }
    }

    @Override
    protected boolean canPersist(BaseValue value)
    {
        return !(value instanceof FormBone bone && bone.isDefault());
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        if (group instanceof ValueBones bones)
        {
            this.fromData(bones.toData());
        }
        else
        {
            super.copy(group);
        }
    }
}
