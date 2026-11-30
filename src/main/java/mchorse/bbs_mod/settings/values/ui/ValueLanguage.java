package mchorse.bbs_mod.settings.values.ui;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.StringType;
import mchorse.bbs_mod.settings.values.core.ValueString;

public class ValueLanguage extends ValueString
{
    public ValueLanguage(String id)
    {
        super(id, "");
    }

    @Override
    public void fromData(BaseType data)
    {
        if (BaseType.isString(data))
        {
            data = new StringType(data.asString().toLowerCase());
        }

        super.fromData(data);
    }
}