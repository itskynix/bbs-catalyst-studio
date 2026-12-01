package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.function.Supplier;

public class NavigationVolumeForm extends Form
{
    public static final Icon ICON = Icons.NAVIGATION_VOLUME;

    public static Supplier<String> displayNameSupplier = () -> "Navigation Volume";

    public final ValueFloat width = new ValueFloat("width", 16F, 1F, 128F);
    public final ValueFloat length = new ValueFloat("length", 16F, 1F, 128F);
    public final ValueFloat height = new ValueFloat("height", 8F, 1F, 64F);

    public final ValueFloat agentRadius = new ValueFloat("agent_radius", 0.3F, 0.1F, 1.5F);
    public final ValueFloat agentHeight = new ValueFloat("agent_height", 1.8F, 0.5F, 4F);
    public final ValueFloat maxStepHeight = new ValueFloat("max_step_height", 1F, 0.1F, 1.25F);

    public final ValueBoolean autoUpdate = new ValueBoolean("auto_update", true);
    public final ValueInt rebuild = new ValueInt("rebuild", 0, 0, Integer.MAX_VALUE);

    public final ValueBoolean showBorders = new ValueBoolean("show_borders", true);
    public final ValueFloat previewOpacity = new ValueFloat("preview_opacity", 0.4F, 0.1F, 1F);
    public final ValueBoolean showGuides = new ValueBoolean("show_guides", true);

    public NavigationVolumeForm()
    {
        super();

        for (var value : new mchorse.bbs_mod.settings.values.base.BaseValue[] {this.width, this.length, this.height, this.agentRadius, this.agentHeight,
            this.maxStepHeight, this.autoUpdate, this.rebuild, this.showBorders, this.previewOpacity, this.showGuides})
        {
            value.invisible();
            this.add(value);
        }
    }

    @Override
    public String getDefaultDisplayName()
    {
        return displayNameSupplier.get();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
