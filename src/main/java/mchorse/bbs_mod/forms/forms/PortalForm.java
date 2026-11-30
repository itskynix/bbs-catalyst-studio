package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;

public class PortalForm extends Form
{
    public static final Icon ICON = Icons.FRUSTUM;

    public static final int SHAPE_RECTANGLE = 0;
    public static final int SHAPE_CIRCLE = 1;

    public final ValueFloat width = new ValueFloat("width", 2F, 0F, 1000F);
    public final ValueFloat height = new ValueFloat("height", 3F, 0F, 1000F);
    public final ValueInt shape = new ValueInt("shape", SHAPE_RECTANGLE, 0, 1);
    public final ValueInt frequency = new ValueInt("frequency", 1, 1, 99);
    public final ValueBoolean showFrame = new ValueBoolean("showFrame", false);
    public final ValueColor frameColor = new ValueColor("frameColor", new Color(1F, 1F, 1F, 0.8F));
    public final ValueFloat qualityScale = new ValueFloat("qualityScale", 100F, 10F, 250F);
    public final ValueBoolean mirror = new ValueBoolean("mirror", false);

    public PortalForm()
    {
        super();

        this.add(this.width);
        this.add(this.height);
        this.add(this.shape);
        this.add(this.frequency);
        this.add(this.showFrame);
        this.add(this.frameColor);
        this.add(this.qualityScale);
        this.add(this.mirror);
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
