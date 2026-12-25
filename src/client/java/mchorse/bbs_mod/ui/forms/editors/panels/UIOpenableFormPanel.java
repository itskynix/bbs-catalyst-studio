package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.actions.OpenableContents;
import mchorse.bbs_mod.film.OpenableModel;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIItemSlots;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.values.UIValues;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.ChestType;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.DirectionProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;

import java.util.List;

public class UIOpenableFormPanel extends UIFormPanel<OpenableForm>
{
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN};
    private static final IKey[] FACING_LABELS = {
        UIKeys.FORMS_EDITORS_DOOR_NORTH, UIKeys.FORMS_EDITORS_DOOR_EAST, UIKeys.FORMS_EDITORS_DOOR_SOUTH, UIKeys.FORMS_EDITORS_DOOR_WEST,
        UIKeys.FORMS_EDITORS_OPENABLE_UP, UIKeys.FORMS_EDITORS_OPENABLE_DOWN
    };
    private static final IKey[] SIDE_LABELS = {
        UIKeys.FORMS_EDITORS_DOOR_HALF_TOP, UIKeys.FORMS_EDITORS_DOOR_HINGE_RIGHT, UIKeys.FORMS_EDITORS_DOOR_HALF_BOTTOM, UIKeys.FORMS_EDITORS_DOOR_HINGE_LEFT
    };
    private static final OpenableModel.Kind[] KINDS = {OpenableModel.Kind.CHEST, OpenableModel.Kind.BARREL, OpenableModel.Kind.SHULKER};

    public UICirculate kind;
    public UIButton block;
    public UICirculate chestFacing;
    public UICirculate facing;
    public UIToggle pair;
    public UICirculate flatSide;
    public UICirculate wallSide;

    private final UIItemSlots slots = new UIItemSlots(() -> this.form.contents.get(), (set) -> this.form.contents.set(set));
    private final UIElement chestFacingRow;
    private final UIElement facingRow;
    private final UIElement flatSideRow;
    private final UIElement wallSideRow;
    private final UIElement angleRow;

    public UIOpenableFormPanel(UIForm editor)
    {
        super(editor);

        this.kind = new UICirculate((c) -> this.setBlock(defaultOf(KINDS[c.getValue()])));
        this.kind.addLabel(UIKeys.FORMS_EDITORS_OPENABLE_KIND_CHEST);
        this.kind.addLabel(UIKeys.FORMS_EDITORS_OPENABLE_KIND_BARREL);
        this.kind.addLabel(UIKeys.FORMS_EDITORS_OPENABLE_KIND_SHULKER);

        this.block = new UIButton(IKey.EMPTY, (b) -> this.openBlocks());
        this.chestFacing = this.facings(4);
        this.facing = this.facings(FACINGS.length);
        this.pair = new UIToggle(UIKeys.FORMS_EDITORS_OPENABLE_PAIR, (b) -> this.change(this.state().with(ChestBlock.CHEST_TYPE, b.getValue() ? ChestType.RIGHT : ChestType.SINGLE)));
        this.flatSide = this.sides(FACING_LABELS);
        this.wallSide = this.sides(SIDE_LABELS);

        this.chestFacingRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_FACING, this.chestFacing);
        this.facingRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_FACING, this.facing);
        this.flatSideRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HINGE, this.flatSide);
        this.wallSideRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HINGE, this.wallSide);

        UISection look = this.section(UIKeys.FORMS_EDITORS_DOOR_LOOK, "openable.look", true);

        look.fields.add(
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_KIND, this.kind),
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_BLOCK, this.block),
            this.chestFacingRow,
            this.facingRow,
            this.pair,
            this.flatSideRow,
            this.wallSideRow
        );

        UITrackpad openness = UIValues.trackpad(() -> this.form.openness);
        UITrackpad angle = UIValues.trackpad(() -> this.form.openAngle);
        UITrackpad threshold = UIValues.trackpad(() -> this.form.openThreshold);

        openness.limit(0D, 1D);
        openness.tooltip(UIKeys.FORMS_EDITORS_OPENABLE_OPENNESS_TOOLTIP);
        angle.limit(15D, 135D);
        angle.tooltip(UIKeys.FORMS_EDITORS_OPENABLE_ANGLE_TOOLTIP);
        threshold.limit(0.1D, 0.9D);
        threshold.tooltip(UIKeys.FILM_REPLAY_OPENABLE_THRESHOLD_TOOLTIP);

        this.angleRow = UI.labelRow(UIKeys.FILM_REPLAY_OPENABLE_ANGLE, angle);

        UISection opening = this.section(UIKeys.FORMS_EDITORS_DOOR_OPENING, "openable.opening", true);

        opening.tooltip(UIKeys.FORMS_EDITORS_OPENABLE_OPENING_TOOLTIP);
        opening.fields.add(
            UI.labelRow(UIKeys.FORMS_EDITORS_OPENABLE_OPENNESS, openness),
            this.angleRow,
            UI.labelRow(UIKeys.FILM_REPLAY_OPENABLE_THRESHOLD, threshold),
            UIValues.toggle(UIKeys.FORMS_HOLD_OPEN_ANGLE, () -> this.form.holdOpen).tooltip(UIKeys.FORMS_HOLD_OPEN_ANGLE_TOOLTIP)
        );

        UISection contents = this.section(UIKeys.FORMS_EDITORS_OPENABLE_CONTENTS, "openable.contents", true);

        contents.tooltip(UIKeys.FORMS_EDITORS_OPENABLE_CONTENTS_TOOLTIP);
        contents.fields.add(
            this.slots,
            UIValues.toggle(UIKeys.FORMS_EDITORS_OPENABLE_SHOW_CONTENTS, () -> this.form.showContents).tooltip(UIKeys.FORMS_EDITORS_OPENABLE_SHOW_CONTENTS_TOOLTIP),
            UIValues.toggle(UIKeys.FORMS_EDITORS_OPENABLE_OPEN_INVENTORY, () -> this.form.openInventory).tooltip(UIKeys.FORMS_EDITORS_OPENABLE_OPEN_INVENTORY_TOOLTIP),
            UIValues.toggle(UIKeys.FORMS_EDITORS_OPENABLE_SOUND, () -> this.form.sound).tooltip(UIKeys.FORMS_EDITORS_OPENABLE_SOUND_TOOLTIP)
        );

        UISection collision = this.section(UIKeys.FORMS_EDITORS_DOOR_COLLISION, "openable.collision", true);

        collision.fields.add(
            UIValues.toggle(UIKeys.FORMS_EDITORS_DOOR_COLLISION, () -> this.form.collision).tooltip(UIKeys.FORMS_EDITORS_OPENABLE_COLLISION_TOOLTIP)
        );

        this.options.add(look, opening, contents, collision);
    }

    private UICirculate facings(int count)
    {
        UICirculate circulate = new UICirculate((c) -> this.change(this.state().with(facingOf(this.state()), FACINGS[c.getValue()])));

        for (int i = 0; i < count; i++)
        {
            circulate.addLabel(FACING_LABELS[i]);
        }

        return circulate;
    }

    private UICirculate sides(IKey[] labels)
    {
        UICirculate circulate = new UICirculate((c) -> this.form.lidSide.set(c.getValue()));

        for (int i = 0; i < 4; i++)
        {
            circulate.addLabel(labels[i]);
        }

        circulate.tooltip(UIKeys.FORMS_EDITORS_OPENABLE_HINGE_TOOLTIP);

        return circulate;
    }

    private static DirectionProperty facingOf(BlockState state)
    {
        return state.contains(Properties.FACING) ? Properties.FACING : Properties.HORIZONTAL_FACING;
    }

    private static Block defaultOf(OpenableModel.Kind kind)
    {
        return switch (kind)
        {
            case BARREL -> Blocks.BARREL;
            case SHULKER -> Blocks.SHULKER_BOX;
            default -> Blocks.CHEST;
        };
    }

    public static List<Block> blocksOf(OpenableModel.Kind kind)
    {
        return Registries.BLOCK.stream().filter((block) -> OpenableModel.kindOf(block.getDefaultState()) == kind).toList();
    }

    private BlockState state()
    {
        return this.form.blockState.get();
    }

    private void setBlock(Block block)
    {
        BlockState old = this.state();
        BlockState state = block.getDefaultState();
        DirectionProperty property = facingOf(state);

        if (property == Properties.HORIZONTAL_FACING && old.get(facingOf(old)).getAxis().isHorizontal())
        {
            state = state.with(property, old.get(facingOf(old)));
        }
        else if (property == Properties.FACING)
        {
            state = state.with(property, old.contains(property) ? old.get(property) : Direction.UP);
        }

        if (OpenableModel.isDouble(old) && state.contains(ChestBlock.CHEST_TYPE))
        {
            state = state.with(ChestBlock.CHEST_TYPE, old.get(ChestBlock.CHEST_TYPE));
        }

        this.change(state);
    }

    private void change(BlockState state)
    {
        if (state.contains(Properties.OPEN))
        {
            state = state.with(Properties.OPEN, false);
        }

        this.form.blockState.set(state);
        this.form.openablePair.set(OpenableModel.isDouble(state));
        this.sync();
    }

    private void openBlocks()
    {
        List<Block> blocks = blocksOf(OpenableModel.kindOf(this.state()));

        this.getContext().replaceContextMenu((menu) ->
        {
            for (Block block : blocks)
            {
                menu.action(Icons.BLOCK, IKey.raw(block.getName().getString()), () -> this.setBlock(block));
            }
        });
    }

    private void sync()
    {
        BlockState state = this.state();
        OpenableModel.Kind kind = OpenableModel.kindOf(state);
        Direction direction = state.get(facingOf(state));
        boolean chest = kind == OpenableModel.Kind.CHEST;
        boolean barrel = kind == OpenableModel.Kind.BARREL;
        boolean vertical = direction.getAxis().isVertical();

        for (int i = 0; i < KINDS.length; i++)
        {
            if (KINDS[i] == kind)
            {
                this.kind.setValue(i);
            }
        }

        for (int i = 0; i < FACINGS.length; i++)
        {
            if (FACINGS[i] == direction)
            {
                (chest ? this.chestFacing : this.facing).setValue(i);
            }
        }

        this.block.label = IKey.raw(state.getBlock().getName().getString());
        this.pair.setValue(OpenableModel.isDouble(state));
        this.flatSide.setValue(this.form.lidSide.get());
        this.wallSide.setValue(this.form.lidSide.get());

        this.chestFacingRow.setVisible(chest);
        this.facingRow.setVisible(!chest);
        this.pair.setVisible(state.contains(ChestBlock.CHEST_TYPE));
        this.flatSideRow.setVisible(barrel && vertical);
        this.wallSideRow.setVisible(barrel && !vertical);
        this.angleRow.setVisible(barrel);
        this.slots.setSize(OpenableModel.isDouble(state) ? OpenableContents.DOUBLE : OpenableContents.SINGLE);
        this.options.resize();
    }

    @Override
    public void startEdit(OpenableForm form)
    {
        super.startEdit(form);

        if (!OpenableModel.isContainer(form.blockState.get()))
        {
            form.blockState.set(Blocks.CHEST.getDefaultState());
        }

        this.sync();
    }
}
