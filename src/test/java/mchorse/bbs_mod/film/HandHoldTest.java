package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChestBlock;
import net.minecraft.state.property.Properties;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.enums.DoorHinge;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.EmptyBlockView;
import org.joml.Vector2f;
import org.joml.Vector3f;

public class HandHoldTest
{
    public static void main(String[] args)
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();

        ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
        StubEntity entity = new StubEntity(null);

        for (int tick = 0; tick < 60; tick++)
        {
            entity.getHold().recorded = tick >= 20 && tick < 40 ? "door" : "";
            keyframes.record(tick, entity, null);
        }

        keyframes.compressItemChannels();

        check(keyframes.holding.getKeyframes().size() == 2, "one key for the grip and one for the release, got " + keyframes.holding.getKeyframes().size());
        check(HandHold.sample(keyframes.holding, 10F).weight() == 0F, "the hand rests long before the grip");
        check(HandHold.sample(keyframes.holding, 20F).weight() == 1F, "the hand is on the handle at the grip");
        check(HandHold.sample(keyframes.holding, 39.9F).weight() == 1F, "the hand stays on the handle");
        check(HandHold.sample(keyframes.holding, 60F).weight() == 0F, "the hand rests after the release");

        float before = 0F;
        boolean released = false;

        for (float tick = 0F; tick < 60F; tick += 0.25F)
        {
            HandHold.Grip grip = HandHold.sample(keyframes.holding, tick);

            check(Math.abs(grip.weight() - before) < 0.1F, "no jump at " + tick);
            check(grip.weight() == 0F || grip.id().equals("door"), "the door stays the same at " + tick);
            check(!released || grip.weight() <= before, "the hand only lowers after the release at " + tick);

            before = grip.weight();
            released |= tick >= 40F;
        }

        ReplayKeyframes later = new ReplayKeyframes("keyframes");

        entity.getHold().recorded = "";

        for (int tick = 0; tick < 5; tick++)
        {
            later.record(tick, entity, null);
        }

        check(later.holding.isEmpty(), "no keys without a grip");

        keyframes.copyOver(later, 30);

        check(HandHold.sample(keyframes.holding, 29F).weight() == 1F, "the earlier part keeps the grip");
        check(HandHold.sample(keyframes.holding, 45F).weight() == 0F, "a new take without a grip lets go");

        checkBothHands();
        checkTargets();
        checkDoubleDoors();
        checkChest();
        checkContainers();

        System.out.println("HandHoldTest passed");
    }

    private static void checkBothHands()
    {
        KeyframeChannel<String> channel = new KeyframeChannel<>(HandHold.ID, KeyframeFactories.STRING);

        channel.insert(20F, "a,b");
        channel.insert(40F, "a");
        channel.insert(60F, "");

        check(HandHold.sample(channel, 30F, true).id().equals("a") && HandHold.sample(channel, 30F, false).id().equals("b"), "each hand has its own door");
        check(HandHold.sample(channel, 50F, true).weight() == 1F, "the right hand stays when only the left one lets go");
        check(HandHold.sample(channel, 43F, false).weight() > 0F && HandHold.sample(channel, 50F, false).weight() == 0F, "the left hand lets go softly");
        check(HandHold.sample(channel, 63F, true).weight() > 0F && HandHold.sample(channel, 63F, false).weight() == 0F, "only the right hand is still on its way back");
        check(HandHold.sample(channel, 17F, false).weight() > 0F, "the left hand reaches out before its key");
        check(HandHold.part("a", false).isEmpty() && HandHold.join("a", "").equals("a"), "a single id is the right hand");
        check(HandHold.part(HandHold.join("", "b"), true).isEmpty() && HandHold.part(HandHold.join("", "b"), false).equals("b"), "a left hand on its own");
    }

    private static void checkTargets()
    {
        BlockPos pos = new BlockPos(-12, 64, 7);
        HandHold.Grip chest = new HandHold.Grip(HandHold.inside(HandHold.block(pos)), 1F);

        check(chest.isInside() && pos.equals(chest.block()), "a chest in the world keeps its place");
        check(new HandHold.Grip("a1b2c3d4", 1F).block() == null && new HandHold.Grip("@1 x", 1F).block() == null, "only a full place is a block");

        HandHold hold = new HandHold();

        hold.right.set(null, new HandHold.Grip("a1b2c3d4", 1F), 1F);
        hold.left.set(null, chest, 1F);

        check(hold.right.getWeight(1F) == 0F, "a missing door doesn't pull the hand");
        check(hold.left.getWeight(1F) == 1F, "a chest in the world pulls the hand without an entity");
    }

    private static void checkDoubleDoors()
    {
        for (Direction facing : Direction.Type.HORIZONTAL)
        {
            BlockState left = Blocks.OAK_DOOR.getDefaultState().with(DoorBlock.FACING, facing).with(DoorBlock.HINGE, DoorHinge.LEFT);
            BlockState right = left.with(DoorBlock.HINGE, DoorHinge.RIGHT);
            BlockPos offset = OpenableAnimator.twinOffset(left);

            check(offset.equals(BlockPos.ORIGIN.subtract(OpenableAnimator.twinOffset(right))), "both leaves point at each other");
            check(OpenableAnimator.isTwin(left, right) && !OpenableAnimator.isTwin(left, left), "a twin has its hinge on the other side");

            Box closed = left.getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBox();
            Box open = left.with(DoorBlock.OPEN, true).getOutlineShape(EmptyBlockView.INSTANCE, BlockPos.ORIGIN).getBoundingBox();
            double side = (open.getCenter().x - 0.5D) * offset.getX() + (open.getCenter().z - 0.5D) * offset.getZ();

            check(closed.getCenter().distanceTo(open.getCenter()) > 0.1D && side < 0D, "the hinge is on the far side of the twin");
        }
    }

    private static void checkChest()
    {
        for (Direction front : Direction.Type.HORIZONTAL)
        {
            BlockState state = Blocks.CHEST.getDefaultState().with(ChestBlock.FACING, front);
            Box body = OpenableShape.body(state, false);
            Box cover = OpenableShape.lidBox(state, false, 1F, 90F, 0);
            Vec3d out = new Vec3d(front.getOffsetX(), 0D, front.getOffsetZ());
            Vec3d eye = new Vec3d(0.5D, 1.62D, 0.5D).add(out.multiply(1.2D));
            Vec3d floor = new Vec3d(0.5D, 0.3D, 0.5D);
            Vec3d lid = new Vec3d(0.5D, 1.1D, 0.5D).subtract(out.multiply(0.4D));

            check(OpenableAnimator.isInside(body, cover, eye, floor.add(floor.subtract(eye))), "looking down goes into the chest");
            check(!OpenableAnimator.isInside(body, cover, eye, lid.add(lid.subtract(eye))), "looking at the lid grabs the lid");

            Vector3f viewer = new Vector3f((float) eye.x, 1F, (float) eye.z);
            Vector3f across = new Vector3f(-front.getOffsetZ(), 0F, front.getOffsetX());

            for (int tick = 0; tick < 400; tick++)
            {
                Vector2f stir = new Vector2f((float) Math.sin(tick), (float) Math.cos(tick * 0.7D));
                Vector3f right = HandleFinder.inside(state, false, viewer, across, true, tick, stir);
                Vector3f left = HandleFinder.inside(state, false, viewer, new Vector3f(across).negate(), false, tick, stir);

                check(within(right) && within(left), "the hands stay in the chest");
                check(right.dot(across) > left.dot(across), "the hands don't cross");
            }
        }
    }

    private static void checkContainers()
    {
        for (BlockState state : new BlockState[] {Blocks.BARREL.getDefaultState(), Blocks.SHULKER_BOX.getDefaultState()})
        {
            for (Direction facing : Direction.values())
            {
                for (int side = 0; side < 4; side++)
                {
                    checkContainer(state.with(Properties.FACING, facing), facing, side);
                }
            }
        }

        check(OpenableModel.kindOf(Blocks.ENDER_CHEST.getDefaultState()) == OpenableModel.Kind.CHEST, "an ender chest opens like a chest");
        check(OpenableModel.partnerOffset(Blocks.ENDER_CHEST.getDefaultState()) == null, "an ender chest has no other half");
        check(OpenableShape.sides(Direction.UP)[OpenableShape.sideAwayFrom(Direction.UP, 2D, 0.5D)] == Direction.EAST, "the lid opens away from the player");
        check(OpenableShape.sides(Direction.UP)[OpenableShape.sideAwayFrom(Direction.UP, 0.5D, -2D)] == Direction.NORTH, "the lid opens away from the player");
    }

    private static void checkContainer(BlockState state, Direction facing, int side)
    {
        boolean barrel = OpenableModel.kindOf(state) == OpenableModel.Kind.BARREL;
        Vector3f center = new Vector3f(0.5F, 0.5F, 0.5F);
        Vector3f up = facing.getUnitVector();
        Vector3f hinge = OpenableShape.sides(facing)[side].getUnitVector();
        Vector3f across = facing.getAxis().isVertical() ? new Vector3f(1F, 0F, 0F) : facing.rotateYCounterclockwise().getUnitVector();
        Vector3f viewer = facing.getAxis().isVertical() ? new Vector3f(0.5F, 1F, 1.7F) : new Vector3f(center).add(new Vector3f(up).mul(1.2F));
        Vector3f previous = null;

        for (int i = 0; i <= 20; i++)
        {
            float openness = i / 20F;
            Vector3f handle = OpenableShape.handle(state, openness, 90F, side, viewer, barrel ? null : across);
            float height = new Vector3f(handle).sub(center).dot(up);

            if (previous != null)
            {
                check(height > new Vector3f(previous).sub(center).dot(up), "the hand rises with the lid");
                check(handle.distance(previous) < 0.12F, "the hand doesn't jump");
            }

            previous = handle;

            Box lid = OpenableShape.lidBox(state, false, openness, 90F, side);
            Box reach = lid.expand(0.08D);

            check(reach.contains(handle.x, handle.y, handle.z), "the hand stays on the lid");
        }

        Vector3f closed = OpenableShape.handle(state, 0F, 90F, side, viewer, barrel ? null : across).sub(center);
        Vector3f open = OpenableShape.handle(state, 1F, 90F, side, viewer, barrel ? null : across).sub(center);

        if (barrel)
        {
            check(closed.dot(hinge) < -0.5F, "the hand is on the edge across the hinge");
            check(open.dot(hinge) > 0.4F && open.dot(up) > 1.4F, "the lid stands on its hinge");
        }
        else
        {
            check(open.distance(new Vector3f(closed).add(new Vector3f(up).mul(0.5F))) < 1.0E-4F, "the lid is lifted");
        }

        Box body = OpenableShape.body(state, false);
        Box cover = OpenableShape.lidBox(state, false, 1F, 90F, side);
        Vec3d eye = new Vec3d(0.5D, 0.5D, 0.5D).add(new Vec3d(new Vector3f(up).mul(barrel ? 2F : 1.1F).add(new Vector3f(hinge).mul(-1.2F))));
        Vec3d target = new Vec3d(new Vector3f(center).add(new Vector3f(up).mul(barrel ? 0.5F : 0.1F)).add(new Vector3f(hinge).mul(barrel ? 0F : -0.49F)));
        Vec3d top = cover.getCenter();

        check(OpenableAnimator.isInside(body, cover, eye, target.add(target.subtract(eye))), "looking into it goes inside");
        check(!OpenableAnimator.isInside(body, cover, eye, top.add(top.subtract(eye))), "looking at the lid grabs the lid");

        for (int tick = 0; tick < 400; tick++)
        {
            Vector2f stir = new Vector2f((float) Math.sin(tick), (float) Math.cos(tick * 0.7D));
            Vector3f right = HandleFinder.inside(state, false, viewer, new Vector3f(across), true, tick, stir);
            Vector3f left = HandleFinder.inside(state, false, viewer, new Vector3f(across).negate(), false, tick, stir);

            check(right.dot(across) > left.dot(across), "the hands don't cross");

            for (Vector3f hand : new Vector3f[] {right, left})
            {
                Vector3f from = new Vector3f(hand).sub(center);
                float height = from.dot(up);
                float beside = new Vector3f(from).sub(new Vector3f(up).mul(height)).length();

                check(beside < 0.43F, "the hands stay in the container");
                check(height > -0.38F && height < (barrel ? 0.32F : 0.14F), "the hands stay below the lid");
            }
        }
    }

    private static boolean within(Vector3f hand)
    {
        return hand.x > 0.1F && hand.x < 0.9F && hand.z > 0.1F && hand.z < 0.9F && hand.y > 0.2F && hand.y < 0.65F;
    }

    private static void check(boolean value, String message)
    {
        if (!value)
        {
            throw new AssertionError(message);
        }
    }
}
