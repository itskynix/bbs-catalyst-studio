package mchorse.bbs_mod.utils.categories;

import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class Category extends ValueGroup
{
    public final ValueString path = new ValueString("path", "");
    public final ValueBoolean expanded = new ValueBoolean("expanded", true);
    public final ValueInt color = new ValueInt("color", 0).color();

    public Category(String id)
    {
        super(id);

        this.add(this.path);
        this.add(this.expanded);
        this.add(this.color);
    }
}
