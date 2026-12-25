package mchorse.bbs_mod.film;

import mchorse.bbs_mod.actions.OpenableTakeover;
import mchorse.bbs_mod.film.pov.PovSlotSet;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.enums.ChestType;
import net.minecraft.client.render.model.BakedQuad;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class OpenableTest
{
    public static void main(String[] args)
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();

        checkChest();
        checkItems();
        checkContents();
        checkTaken();
        checkTokens();
        checkPressing();
        checkPushing();
        checkLifting();
        checkCollision();
        checkSounds();
        System.out.println("OpenableTest passed");
    }

    private static void checkChest()
    {
        for (ChestType type : ChestType.values())
        {
            QuadCutter.Hollow body = ChestModel.body(type);
            List<BakedQuad> quads = new ArrayList<>(body.body());

            quads.addAll(body.walls());
            check(body.walls().size() == (type == ChestType.SINGLE ? 4 : 3), "a double chest has no wall in the middle");

            for (BakedQuad wall : body.walls())
            {
                float u = Float.intBitsToFloat(wall.getVertexData()[QuadCutter.U]) * 64F;

                check(type != ChestType.LEFT || u >= 14F, "the left half has no west texture");
                check(type != ChestType.RIGHT || u <= 29F || u >= 43F, "the right half has no east texture");
            }

            for (BakedQuad quad : quads)
            {
                Vector3f[] corners = new Vector3f[4];
                int[] data = quad.getVertexData();

                for (int i = 0; i < 4; i++)
                {
                    int at = i * QuadCutter.VERTEX;
                    float u = Float.intBitsToFloat(data[at + QuadCutter.U]);
                    float v = Float.intBitsToFloat(data[at + QuadCutter.U + 1]);

                    corners[i] = new Vector3f(Float.intBitsToFloat(data[at]), Float.intBitsToFloat(data[at + 1]), Float.intBitsToFloat(data[at + 2]));
                    check(u >= 0F && u <= 1F && v >= 19F / 64F - 1.0E-4F && v <= 43F / 64F + 1.0E-4F, "the texture stays on the chest body");
                    check(corners[i].y <= ChestModel.HEIGHT + 1.0E-4F, "the body ends under the lid");
                }

                Vector3f normal = new Vector3f(corners[1]).sub(corners[0]).cross(new Vector3f(corners[2]).sub(corners[0]));

                check(normal.length() > 1.0E-4F, "no quad is empty");
                check(normal.dot(quad.getFace().getUnitVector()) > 0F, "the quads face outwards");
            }
        }
    }

    private static void checkItems()
    {
        for (Direction front : Direction.Type.HORIZONTAL)
        {
            for (ChestType type : ChestType.values())
            {
                BlockState state = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, front).with(ChestBlock.CHEST_TYPE, type);
                boolean pair = type != ChestType.SINGLE;
                ContainerItems.Frame frame = ContainerItems.frame(state, pair, 0);
                Box box = PushSession.shape(state, pair).contract(0.05D);

                for (int slot = 0; slot < (pair ? 54 : 27); slot++)
                {
                    Vector3f place = ContainerItems.place(frame, slot, pair ? 54 : 27, 1);

                    check(box.contains(place.x, place.y, place.z), "the items lie in the chest");
                }

                Vector3f first = ContainerItems.place(frame, 0, 27, 0).sub(ContainerItems.place(frame, 8, 27, 0));
                Vector3f lines = ContainerItems.place(frame, 0, 27, 0).sub(ContainerItems.place(frame, 18, 27, 0));

                check(first.dot(front.rotateYClockwise().getUnitVector()) > 0.3F, "the first slot is on the left");
                check(lines.dot(front.getOpposite().getUnitVector()) > 0.3F, "the first row is at the back");
            }
        }
    }

    private static void checkContents()
    {
        OpenableForm form = new OpenableForm();
        PovSlotSet slots = PovSlotSet.ofSize(27).with(4, new ItemStack(Items.DIAMOND, 3)).with(20, new ItemStack(Items.BREAD));

        form.contents.set(slots);
        form.sound.set(false);

        OpenableForm copy = new OpenableForm();

        copy.contents.fromData(form.contents.toData());
        copy.sound.fromData(form.sound.toData());
        check(copy.contents.get().equals(slots) && !copy.sound.get(), "the contents are saved");
        check(form.contents.isVisible(), "the contents have a track");
        check(!form.sound.isVisible() && !form.openInventory.isVisible(), "the settings have no track");
    }

    private static void checkTaken()
    {
        List<ItemStack> before = new ArrayList<>();
        List<ItemStack> after = new ArrayList<>();

        for (int i = 0; i < 9; i++)
        {
            before.add(ItemStack.EMPTY);
            after.add(ItemStack.EMPTY);
        }

        check(ContainerSession.taken(before, after) == -1, "nothing is taken");
        before.set(2, new ItemStack(Items.BREAD));
        after.set(3, new ItemStack(Items.BREAD));
        check(ContainerSession.taken(before, after) == -1, "moving an item is not taking it");
        after.set(7, new ItemStack(Items.DIAMOND));
        check(ContainerSession.taken(before, after) == 7, "the taken item is found");
    }

    private static void checkTokens()
    {
        String push = HandHold.push("abc");
        HandHold.Grip grip = new HandHold.Grip(push, 1F);

        check(grip.isPush() && !grip.isInside() && !grip.isBlock() && grip.id().equals("abc"), "a push names its block");
        check(HandHold.push(push).equals(push) && HandHold.outside(push).equals("abc"), "the push mark comes off");
        check(HandHold.strain(1F) == 1F && HandHold.strain(-1F) == -1F && HandHold.strain(0F) > 0.2F, "the body braces while standing");
    }

    private static void checkPressing()
    {
        BlockPos pos = BlockPos.ORIGIN;

        for (Block block : new Block[] {Blocks.STONE_BUTTON, Blocks.LEVER})
        {
            for (BlockFace face : BlockFace.values())
            {
                for (Direction facing : Direction.Type.HORIZONTAL)
                {
                    for (boolean powered : new boolean[] {false, true})
                    {
                        BlockState state = block.getDefaultState().with(Properties.BLOCK_FACE, face).with(Properties.HORIZONTAL_FACING, facing).with(Properties.POWERED, powered);
                        Vector3f point = block == Blocks.LEVER ? PressPoint.lever(state, powered ? 1F : 0F) : PressPoint.find(state, pos, new Vector3f(), 0F);
                        Direction out = face == BlockFace.FLOOR ? Direction.UP : face == BlockFace.CEILING ? Direction.DOWN : facing;
                        float height = new Vector3f(point).sub(0.5F, 0.5F, 0.5F).dot(out.getUnitVector()) + 0.5F;

                        check(PressPoint.isPressable(state), "it can be pressed");
                        check(height > 0.1F && height < 0.65F, "the hand is in front of it");

                        if (block == Blocks.LEVER)
                        {
                            Direction down = face == BlockFace.WALL ? Direction.DOWN : facing;
                            float along = new Vector3f(point).sub(0.5F, 0.5F, 0.5F).dot(down.getUnitVector());

                            check(powered ? along > 0.4F : along < -0.4F, "the hand follows the lever");
                        }
                    }
                }
            }
        }

        BlockState lever = Blocks.LEVER.getDefaultState();
        BlockPos at = new BlockPos(5, 5, 5);
        Vector3f previous = PressPoint.find(lever.with(Properties.POWERED, false), at, new Vector3f(), 10F);

        for (int i = 1; i <= 40; i++)
        {
            Vector3f next = PressPoint.find(lever.with(Properties.POWERED, i > 5), at, new Vector3f(), 10F + i * 0.2F);

            check(next.distance(previous) < 0.08F, "the hand doesn't jump with the lever");
            previous = next;
        }
    }

    private static void checkPushing()
    {
        check(OpenableTakeover.isPushable(Blocks.CHEST.getDefaultState()) && OpenableTakeover.isPushable(Blocks.CRAFTING_TABLE.getDefaultState()), "furniture can be pushed");
        check(!OpenableTakeover.isPushable(Blocks.BEDROCK.getDefaultState()) && !OpenableTakeover.isPushable(Blocks.OBSIDIAN.getDefaultState())
            && !OpenableTakeover.isPushable(Blocks.WATER.getDefaultState()) && !OpenableTakeover.isPushable(Blocks.AIR.getDefaultState()), "bedrock, obsidian, water and air can't be pushed");

        for (BlockState state : new BlockState[] {Blocks.CHEST.getDefaultState(), Blocks.CRAFTING_TABLE.getDefaultState()})
        {
            for (Direction direction : Direction.Type.HORIZONTAL)
            {
                BlockForm form = new BlockForm();

                form.blockState.set(state);

                Box box = PushSession.shape(state, false);
                Vector3f back = direction.getOpposite().getUnitVector();
                Vector3f viewer = new Vector3f(0.5F, 1F, 0.5F).add(back.mul(1.1F));
                Vector3f across = direction.rotateYClockwise().getUnitVector();
                Vector3f right = HandleFinder.pushed(form, viewer, across);
                Vector3f left = HandleFinder.pushed(form, viewer, new Vector3f(across).negate());

                check(right.dot(across) - left.dot(across) > 0.4F, "the hands are apart");
                check(box.expand(0.07D).contains(right.x, right.y, right.z) && !box.contains(right.x, right.y, right.z), "the hands lie on the block");
                check(right.distance(viewer) < 0.9F, "the hands are on the near side");

                Vec3d player = new Vec3d(viewer.x, 0D, viewer.z);

                check(PushSession.fits(player, direction, box), "the block in front can be pushed");
                check(!PushSession.fits(player, direction.getOpposite(), box), "the block behind can't be pushed");
                check(!PushSession.fits(player, direction.rotateYClockwise(), box), "the block beside can't be pushed");
                check(!PushSession.fits(player.add(0D, 1D, 0D), direction, box), "the block below can't be pushed");
            }
        }
    }

    private static void checkLifting()
    {
        Box box = PushSession.shape(Blocks.OAK_PLANKS.getDefaultState(), false);

        for (Direction direction : Direction.Type.HORIZONTAL)
        {
            Vec3d back = Vec3d.of(direction.getOpposite().getVector());
            Vec3d edge = new Vec3d(0.5D, 1D, 0.5D).add(back.multiply(0.96D));

            check(PushSession.isBelow(edge, direction, box), "a block one step below can be lifted");
            check(!PushSession.fits(edge, direction, box), "it isn't pushed while it is below");
            check(!PushSession.isBelow(edge.add(0D, 1D, 0D), direction, box), "a block two steps below is out of reach");
            check(!PushSession.isBelow(edge.subtract(0D, 1D, 0D), direction, box), "a block on the same floor isn't lifted");
            check(!PushSession.isBelow(new Vec3d(0.5D, 1D, 0.5D), direction, box), "nobody lifts the block they stand on");
            check(!PushSession.isBelow(edge.add(back), direction, box), "a far block is out of reach");

            BlockForm form = new BlockForm();
            Vector3f across = direction.rotateYClockwise().getUnitVector();
            Vector3f previous = null;

            form.blockState.set(Blocks.OAK_PLANKS.getDefaultState());

            for (int i = 0; i <= 100; i++)
            {
                Vector3f viewer = edge.toVector3f().add(0F, 1F - i / 100F, 0F);
                Vector3f hand = HandleFinder.pushed(form, viewer, across);

                check(box.expand(0.07D).contains(hand.x, hand.y, hand.z), "the hand stays on the block");
                check(previous == null || previous.distance(hand) < 0.06F, "the hand slides over the edge without a jump");
                check(i > 0 || hand.y > 1F, "the hand holds the top of a sunken block");
                previous = hand;
            }
        }
    }

    private static void checkCollision()
    {
        BlockForm plain = new BlockForm();

        check(!DoorCollision.isSolid(plain), "old block characters stay as they were");
        check(!plain.collision.isVisible() && !plain.takenOver.isVisible(), "the settings have no track");
        plain.collision.set(true);
        check(DoorCollision.isSolid(plain) && DoorCollision.isSolid(new OpenableForm()) && DoorCollision.isSolid(new DoorForm()), "solid characters stop the player");
        check(new DoorForm().collision.isVisible(), "the door keeps its track");

        Block[] blocks = {Blocks.OAK_PLANKS, Blocks.OAK_STAIRS, Blocks.TORCH};
        int[] counts = {1, 2, 0};

        for (int i = 0; i < blocks.length; i++)
        {
            List<DoorCollision.Leaf> leaves = new ArrayList<>();

            plain.blockState.set(blocks[i].getDefaultState());
            DoorCollision.describe(plain, leaves::add);
            check(counts[i] == 2 ? leaves.size() >= 2 : leaves.size() == counts[i], "the collision has the shape of the block");
        }
    }

    private static void checkSounds()
    {
        check(OpenableSounds.volume(0F) == 0F, "a still lid is silent");
        check(OpenableSounds.volume(0.02F) < OpenableSounds.volume(0.1F) && OpenableSounds.pitch(0.02F) < OpenableSounds.pitch(0.1F), "a fast lid is louder and higher");
        check(OpenableSounds.volume(1F) <= 1F && OpenableSounds.pitch(1F) <= 2F && OpenableSounds.pitch(0F) >= 0.5F, "the sound stays in range");
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }
}
