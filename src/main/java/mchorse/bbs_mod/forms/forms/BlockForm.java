package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.forms.forms.utils.FormLatticeValues;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.settings.values.mc.ValueBlockState;
import mchorse.bbs_mod.settings.values.core.ValueColor;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.registry.Registries;

public class BlockForm extends Form implements ILatticeForm
{
    public static final Icon ICON = Icons.BLOCK;

    public final ValueBlockState blockState = new ValueBlockState("block_state");
    public final ValueColor color = new ValueColor("color", Color.white());
    public final FormFxValues fx = new FormFxValues(this);
    public final FormLatticeValues latticeValues = new FormLatticeValues(this);

    public final ValueFloat openness = new ValueFloat("openness", 0F, -1F, 1F);
    public final ValueFloat openAngle = new ValueFloat("open_angle", 90F, 15F, 135F);
    public final ValueBoolean openablePair = new ValueBoolean("openable_pair", false);
    public final ValueBoolean collision;
    public final ValueBoolean takenOver = new ValueBoolean("taken_over", false);

    @Override
    public ValueLattice getLattice()
    {
        return this.latticeValues.lattice;
    }

    public BlockForm()
    {
        this(false);

        this.collision.invisible();
    }

    protected BlockForm(boolean collision)
    {
        this.collision = new ValueBoolean("collision", collision);

        this.add(this.blockState);
        this.add(this.color);
        this.add(this.openness);
        this.openAngle.invisible();
        this.add(this.openAngle);
        this.openablePair.invisible();
        this.add(this.openablePair);
        this.add(this.collision);
        this.takenOver.invisible();
        this.add(this.takenOver);
    }

    @Override
    protected String getDefaultDisplayName()
    {
        return Registries.BLOCK.getId(this.blockState.get().getBlock()).toString();
    }

    @Override
    public Icon getIcon()
    {
        return ICON;
    }

}