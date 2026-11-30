package mchorse.bbs_mod.forms.forms.utils;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.base.BaseValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueGroup;

import java.util.Map;

public class ValueMaterials extends ValueGroup
{
    public ValueMaterials(String id)
    {
        super(id);
    }

    public FormMaterial getMaterial(String name)
    {
        return this.get(name) instanceof FormMaterial material ? material : null;
    }

    public FormMaterial getOrCreate(String name)
    {
        FormMaterial material = this.getMaterial(name);

        if (material == null)
        {
            material = new FormMaterial(name);

            this.preNotify();
            this.add(material);
            this.postNotify();
        }

        return material;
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
            FormMaterial material = new FormMaterial(entry.getKey());

            this.add(material);
            material.fromData(entry.getValue());
        }
    }

    @Override
    public void copy(BaseValueGroup group)
    {
        if (group instanceof ValueMaterials materials)
        {
            this.fromData(materials.toData());
        }
        else
        {
            super.copy(group);
        }
    }
}
