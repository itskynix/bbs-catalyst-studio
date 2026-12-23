package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import net.minecraft.block.Blocks;

public class DoorForm extends BlockForm
{
    public static final Icon ICON = Icons.INTERACTIVE_OPENABLES;

    public final ValueFloat openThreshold = new ValueFloat("open_threshold", 0.5F, 0.1F, 0.9F);
    public final ValueBoolean holdOpen = new ValueBoolean("hold_open", false);
    public final ValueFloat autoOpenRadius = new ValueFloat("auto_open_radius", 2.5F, 1F, 6F);
    public final ValueInt autoOpenTicks = new ValueInt("auto_open_ticks", 6, 2, 30);
    public final ValueInt autoCloseDelay = new ValueInt("auto_close_delay", 20, 0, 200);
    public final ValueBoolean autoOpenAway = new ValueBoolean("auto_open_away", true);
    public final ValueBoolean collision = new ValueBoolean("collision", true);
    public final ValueFloat handleUp = new ValueFloat("handle_up", 0F, -1F, 1F);
    public final ValueFloat handleIn = new ValueFloat("handle_in", 0F, -0.2F, 0.6F);

    public DoorForm()
    {
        super();

        this.blockState.set(Blocks.OAK_DOOR.getDefaultState());
        this.openablePair.set(true);

        this.add(this.openThreshold);
        this.add(this.holdOpen);
        this.add(this.autoOpenRadius);
        this.add(this.autoOpenTicks);
        this.add(this.autoCloseDelay);
        this.add(this.autoOpenAway);
        this.add(this.collision);
        this.add(this.handleUp);
        this.add(this.handleIn);
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
