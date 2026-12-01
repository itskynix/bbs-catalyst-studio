package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.core.ValueLink;
import mchorse.bbs_mod.utils.colors.Color;

public class ExtrudedForm extends Form
{
    public static final Icon ICON = Icons.EXTRUDED_IMAGE;

    public final ValueLink texture = new ValueLink("texture", null);
    public final ValueColor color = new ValueColor("color", Color.white());
    public final ValueBoolean billboard = new ValueBoolean("billboard", false);
    public final ValueBoolean shading = new ValueBoolean("shading", true);
    public final ValueFloat extrudeDepth = new ValueFloat("extrude_depth", 1F, 0F, 20F);
    public final FormFxValues fx = new FormFxValues(this);

    public ExtrudedForm()
    {
        super();

        this.add(this.texture);
        this.add(this.color);
        this.add(this.billboard);
        this.add(this.shading);
        this.add(this.extrudeDepth);
    }

    @Override
    public String getDefaultDisplayName()
    {
        Link link = this.texture.get();

        return link == null ? "none" : link.toString();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }

}