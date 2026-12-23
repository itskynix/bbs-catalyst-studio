package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIButton;
import mchorse.bbs_mod.ui.framework.elements.buttons.UICirculate;
import mchorse.bbs_mod.ui.framework.elements.input.UITrackpad;
import mchorse.bbs_mod.ui.framework.elements.UISection;
import mchorse.bbs_mod.ui.utils.UI;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.values.UIValues;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.enums.BlockHalf;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.Direction;

import java.util.ArrayList;
import java.util.List;

public class UIDoorFormPanel extends UIFormPanel<DoorForm>
{
    private static final Direction[] FACINGS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private static final int DOOR = 0;
    private static final int TRAPDOOR = 1;
    private static final int GATE = 2;

    public UICirculate kind;
    public UIButton block;
    public UICirculate facing;
    public UICirculate hinge;
    public UICirculate half;

    private final UIElement hingeRow;
    private final UIElement halfRow;

    public UIDoorFormPanel(UIForm editor)
    {
        super(editor);

        this.kind = new UICirculate((c) -> this.setBlock(defaultOf(c.getValue())));
        this.kind.addLabel(UIKeys.FORMS_EDITORS_DOOR_KIND_DOOR);
        this.kind.addLabel(UIKeys.FORMS_EDITORS_DOOR_KIND_TRAPDOOR);
        this.kind.addLabel(UIKeys.FORMS_EDITORS_DOOR_KIND_GATE);

        this.block = new UIButton(IKey.EMPTY, (b) -> this.openBlocks());

        this.facing = new UICirculate((c) -> this.change(this.state().with(Properties.HORIZONTAL_FACING, FACINGS[c.getValue()])));
        this.facing.addLabel(UIKeys.FORMS_EDITORS_DOOR_NORTH);
        this.facing.addLabel(UIKeys.FORMS_EDITORS_DOOR_EAST);
        this.facing.addLabel(UIKeys.FORMS_EDITORS_DOOR_SOUTH);
        this.facing.addLabel(UIKeys.FORMS_EDITORS_DOOR_WEST);

        this.hinge = new UICirculate((c) -> this.change(this.state().with(DoorBlock.HINGE, c.getValue() == 0 ? DoorHinge.LEFT : DoorHinge.RIGHT)));
        this.hinge.addLabel(UIKeys.FORMS_EDITORS_DOOR_HINGE_LEFT);
        this.hinge.addLabel(UIKeys.FORMS_EDITORS_DOOR_HINGE_RIGHT);

        this.half = new UICirculate((c) -> this.change(this.state().with(TrapdoorBlock.HALF, c.getValue() == 0 ? BlockHalf.BOTTOM : BlockHalf.TOP)));
        this.half.addLabel(UIKeys.FORMS_EDITORS_DOOR_HALF_BOTTOM);
        this.half.addLabel(UIKeys.FORMS_EDITORS_DOOR_HALF_TOP);

        this.hingeRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HINGE, this.hinge);
        this.halfRow = UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HALF, this.half);

        UISection look = this.section(UIKeys.FORMS_EDITORS_DOOR_LOOK, "door.look", true);

        look.fields.add(
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_KIND, this.kind),
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_BLOCK, this.block),
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_FACING, this.facing),
            this.hingeRow,
            this.halfRow
        );

        UISection opening = this.section(UIKeys.FORMS_EDITORS_DOOR_OPENING, "door.opening", true);

        opening.fields.add(
            UI.labelRow(UIKeys.FILM_REPLAY_OPENABLE_ANGLE, this.trackpad(() -> this.form.openAngle, 15D, 135D, false, UIKeys.FILM_REPLAY_OPENABLE_ANGLE_TOOLTIP)),
            UI.labelRow(UIKeys.FILM_REPLAY_OPENABLE_THRESHOLD, this.trackpad(() -> this.form.openThreshold, 0.1D, 0.9D, false, UIKeys.FILM_REPLAY_OPENABLE_THRESHOLD_TOOLTIP)),
            UIValues.toggle(UIKeys.FORMS_HOLD_OPEN_ANGLE, () -> this.form.holdOpen).tooltip(UIKeys.FORMS_HOLD_OPEN_ANGLE_TOOLTIP)
        );

        UISection auto = this.section(UIKeys.FORMS_EDITORS_DOOR_AUTO, "door.auto", true);

        auto.tooltip(UIKeys.FORMS_EDITORS_DOOR_AUTO_TOOLTIP);
        auto.fields.add(
            UI.labelRow(UIKeys.FILM_REPLAY_AUTO_OPEN_RADIUS, this.trackpad(() -> this.form.autoOpenRadius, 1D, 6D, false, UIKeys.FILM_REPLAY_AUTO_OPEN_RADIUS_TOOLTIP)),
            UI.labelRow(UIKeys.FILM_REPLAY_AUTO_OPEN_TICKS, this.trackpad(() -> this.form.autoOpenTicks, 2D, 30D, true, UIKeys.FILM_REPLAY_AUTO_OPEN_TICKS_TOOLTIP)),
            UI.labelRow(UIKeys.FILM_REPLAY_AUTO_CLOSE_DELAY, this.trackpad(() -> this.form.autoCloseDelay, 0D, 200D, true, UIKeys.FILM_REPLAY_AUTO_CLOSE_DELAY_TOOLTIP)),
            UIValues.toggle(UIKeys.FILM_REPLAY_AUTO_OPEN_AWAY, () -> this.form.autoOpenAway).tooltip(UIKeys.FILM_REPLAY_AUTO_OPEN_AWAY_TOOLTIP)
        );

        UISection collision = this.section(UIKeys.FORMS_EDITORS_DOOR_COLLISION, "door.collision", true);

        collision.fields.add(
            UIValues.toggle(UIKeys.FORMS_EDITORS_DOOR_COLLISION, () -> this.form.collision).tooltip(UIKeys.FORMS_EDITORS_DOOR_COLLISION_TOOLTIP)
        );

        UISection handle = this.section(UIKeys.FORMS_EDITORS_DOOR_HANDLE, "door.handle", true);

        handle.tooltip(UIKeys.FORMS_EDITORS_DOOR_HANDLE_TOOLTIP);
        handle.fields.add(
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HANDLE_UP, this.trackpad(() -> this.form.handleUp, -1D, 1D, false, UIKeys.FORMS_EDITORS_DOOR_HANDLE_UP_TOOLTIP)),
            UI.labelRow(UIKeys.FORMS_EDITORS_DOOR_HANDLE_IN, this.trackpad(() -> this.form.handleIn, -0.2D, 0.6D, false, UIKeys.FORMS_EDITORS_DOOR_HANDLE_IN_TOOLTIP))
        );

        this.options.add(look, opening, handle, auto, collision);
    }

    private UITrackpad trackpad(java.util.function.Supplier<? extends mchorse.bbs_mod.settings.values.base.BaseValueNumber<?>> value, double min, double max, boolean integer, IKey tooltip)
    {
        UITrackpad trackpad = UIValues.trackpad(value);

        trackpad.limit(min, max, integer);
        trackpad.tooltip(tooltip);

        return trackpad;
    }

    public static int kindOf(BlockState state)
    {
        Block block = state.getBlock();

        if (block instanceof TrapdoorBlock)
        {
            return TRAPDOOR;
        }

        if (block instanceof FenceGateBlock)
        {
            return GATE;
        }

        return DOOR;
    }

    public static List<Block> blocksOf(int kind)
    {
        List<Block> blocks = new ArrayList<>();

        for (Block block : Registries.BLOCK)
        {
            boolean match = switch (kind)
            {
                case TRAPDOOR -> block instanceof TrapdoorBlock;
                case GATE -> block instanceof FenceGateBlock;
                default -> block instanceof DoorBlock;
            };

            if (match)
            {
                blocks.add(block);
            }
        }

        return blocks;
    }

    private static Block defaultOf(int kind)
    {
        return switch (kind)
        {
            case TRAPDOOR -> Blocks.OAK_TRAPDOOR;
            case GATE -> Blocks.OAK_FENCE_GATE;
            default -> Blocks.OAK_DOOR;
        };
    }

    private BlockState state()
    {
        return this.form.blockState.get();
    }

    private void setBlock(Block block)
    {
        BlockState old = this.state();
        BlockState state = block.getDefaultState();

        if (old.contains(Properties.HORIZONTAL_FACING) && state.contains(Properties.HORIZONTAL_FACING))
        {
            state = state.with(Properties.HORIZONTAL_FACING, old.get(Properties.HORIZONTAL_FACING));
        }

        if (old.contains(DoorBlock.HINGE) && state.contains(DoorBlock.HINGE))
        {
            state = state.with(DoorBlock.HINGE, old.get(DoorBlock.HINGE));
        }

        if (old.contains(TrapdoorBlock.HALF) && state.contains(TrapdoorBlock.HALF))
        {
            state = state.with(TrapdoorBlock.HALF, old.get(TrapdoorBlock.HALF));
        }

        this.change(state);
    }

    private void change(BlockState state)
    {
        if (state.contains(Properties.OPEN))
        {
            state = state.with(Properties.OPEN, false);
        }

        if (state.contains(DoorBlock.HALF))
        {
            state = state.with(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        }

        this.form.blockState.set(state);
        this.form.openablePair.set(state.getBlock() instanceof DoorBlock);
        this.sync();
    }

    private void openBlocks()
    {
        List<Block> blocks = blocksOf(kindOf(this.state()));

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
        int kind = kindOf(state);

        this.kind.setValue(kind);
        this.block.label = IKey.raw(state.getBlock().getName().getString());

        if (state.contains(Properties.HORIZONTAL_FACING))
        {
            Direction direction = state.get(Properties.HORIZONTAL_FACING);

            for (int i = 0; i < FACINGS.length; i++)
            {
                if (FACINGS[i] == direction)
                {
                    this.facing.setValue(i);
                }
            }
        }

        if (state.contains(DoorBlock.HINGE))
        {
            this.hinge.setValue(state.get(DoorBlock.HINGE) == DoorHinge.LEFT ? 0 : 1);
        }

        if (state.contains(TrapdoorBlock.HALF))
        {
            this.half.setValue(state.get(TrapdoorBlock.HALF) == BlockHalf.BOTTOM ? 0 : 1);
        }

        this.hingeRow.setVisible(kind == DOOR);
        this.halfRow.setVisible(kind == TRAPDOOR);
        this.options.resize();
    }

    @Override
    public void startEdit(DoorForm form)
    {
        super.startEdit(form);

        this.sync();
    }
}
