package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.mc.ValueSlots;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import net.minecraft.block.Blocks;

public class OpenableForm extends BlockForm
{
    public static final Icon ICON = Icons.INTERACTIVE_OPENABLES;

    public final ValueInt lidSide = new ValueInt("lid_side", 0, 0, 3);
    public final ValueFloat openThreshold = new ValueFloat("open_threshold", 0.5F, 0.1F, 0.9F);
    public final ValueBoolean holdOpen = new ValueBoolean("hold_open", false);
    public final ValueSlots contents = new ValueSlots("contents");
    public final ValueBoolean showContents = new ValueBoolean("show_contents", true);
    public final ValueBoolean openInventory = new ValueBoolean("open_inventory", true);
    public final ValueBoolean sound = new ValueBoolean("sound", true);

    public OpenableForm()
    {
        super(true);

        this.blockState.set(Blocks.CHEST.getDefaultState());
        this.lidSide.invisible();
        this.openThreshold.invisible();
        this.holdOpen.invisible();
        this.collision.invisible();
        this.showContents.invisible();
        this.openInventory.invisible();
        this.sound.invisible();

        this.add(this.lidSide);
        this.add(this.openThreshold);
        this.add(this.holdOpen);
        this.add(this.contents);
        this.add(this.showContents);
        this.add(this.openInventory);
        this.add(this.sound);
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }
}
