package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.colors.Color;

public class LightForm extends Form
{
    public static final Icon ICON = Icons.SUN;

    public static final int POINT = 0;
    public static final int SPOT = 1;
    public static final int DIRECTIONAL = 2;

    public final ValueInt lightType = new ValueInt("light_type", POINT, 0, 2);
    public final ValueColor color = new ValueColor("light_color", new Color(1F, 0.95F, 0.85F, 1F));
    public final ValueFloat intensity = new ValueFloat("light_intensity", 1F, 0F, 16F);
    public final ValueFloat radius = new ValueFloat("light_radius", 8F, 0.1F, 128F);
    public final ValueFloat spotAngle = new ValueFloat("light_spot_angle", 45F, 1F, 170F);
    public final ValueBoolean marker = new ValueBoolean("light_marker", true);

    public LightForm()
    {
        this.marker.invisible();

        this.add(this.lightType);
        this.add(this.color);
        this.add(this.intensity);
        this.add(this.radius);
        this.add(this.spotAngle);
        this.add(this.marker);
    }

    @Override
    protected String getDefaultDisplayName()
    {
        return switch (this.lightType.get())
        {
            case SPOT -> "Spot Light";
            case DIRECTIONAL -> "Directional Light";
            default -> "Point Light";
        };
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
