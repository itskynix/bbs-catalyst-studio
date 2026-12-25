package mchorse.bbs_mod.film;

import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.climb.ClimbChannel;
import mchorse.bbs_mod.climb.ClimbFrame;
import mchorse.bbs_mod.climb.ClimbPlan;
import mchorse.bbs_mod.climb.ClimbProbe;
import mchorse.bbs_mod.climb.ClimbShift;
import mchorse.bbs_mod.climb.ClimbTimeline;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.StubEntity;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import net.minecraft.Bootstrap;
import net.minecraft.SharedConstants;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

public class ClimbTest
{
    private static final Vec3d FEET = new Vec3d(0.5D, 0D, 0.4D);

    public static void main(String[] args)
    {
        SharedConstants.createGameVersion();
        Bootstrap.initialize();
        KeyframeFactories.FACTORIES.put("string", KeyframeFactories.STRING);
        KeyframeFactories.FACTORIES.put("double", KeyframeFactories.DOUBLE);

        checkHeights();
        checkLegs();
        checkDirections();
        checkMotion();
        checkShifts();
        checkRises();
        checkLostHold();
        checkTired();
        checkShiftFilm();
        checkFilm();

        System.out.println("Climb test passed");
    }

    private static void checkHeights()
    {
        ClimbPlan jump = find(wall(1), FEET, true);
        List<Box> step = wall(1);

        check(jump.isVault() && jump.frame(1F).position().z > 2.2D && Math.abs(jump.frame(1F).position().y) < 0.01D, "one block is jumped over");
        step.add(new Box(-1D, 0D, 2D, 2D, 1D, 5D));
        check(find(step, FEET, true).isHop() && Math.abs(find(step, FEET, true).frame(1F).position().y - 1D) < 0.01D, "with more blocks behind the character jumps on top");
        check(!find(wall(2), FEET, true).hang(), "two blocks are climbed without hanging");
        check(find(wall(3), FEET, true).hang(), "three blocks are climbed from a hang");
        check(find(wall(4), FEET, true).kind() == ClimbPlan.TALL, "four blocks need a run up the wall");

        List<Box> smooth = floor();

        smooth.add(new Box(-1D, 2D, 1D, 2D, 4D, 2D));
        check(find(smooth, FEET, true) == null, "four blocks need a stone to kick off");
        check(find(wall(5), FEET, true) == null, "five blocks are too high");
        check(find(wall(4), FEET.add(0D, 2.2D, 0D), true).airborne(), "a high ledge is caught from the air");
        check(find(wall(2), FEET.add(0D, 0D, -1.5D), true) == null, "a far wall is not climbed");

        for (double height : new double[] {1D, 1.5D, 2D, 3D, 4D})
        {
            ClimbPlan over = find(thin(height), new Vec3d(0.5D, 0D, 0.8D), true);

            check(over != null && over.isOver() && over.open(), "a thin wall of " + height + " is vaulted");

            Vector3d end = over.frame(1F).position();

            check(end.z > 1.9D && Math.abs(end.y) < 0.01D, "the vault over " + height + " ends on the ground behind, got " + end);
        }

        check(find(thin(5D), new Vec3d(0.5D, 0D, 0.8D), true) == null, "a thin wall of five blocks is too high");

        List<Box> cliff = thin(2D);

        cliff.set(0, new Box(-4D, -1D, -4D, 5D, 0D, 1.6D));

        ClimbPlan deep = find(cliff, new Vec3d(0.5D, 0D, 0.8D), true);

        check(deep.isFalling() && Math.abs(deep.frame(1F).position().y - 2D + ClimbPlan.FREE_FALL) < 0.01D, "above a drop the character is let go in the air");

        List<Box> slab = floor();

        slab.add(new Box(-1D, 0D, 1D, 2D, 1.5D, 2D));
        check(find(slab, FEET, true) != null, "one and a half blocks are climbed");

        List<Box> roofed = wall(3);

        roofed.add(new Box(-1D, 3.5D, 1D, 2D, 5D, 2D));

        ClimbPlan hanging = find(roofed, FEET, true);

        check(hanging != null && !hanging.open(), "without room on top the character only hangs");
        check(hanging.frame(1F).get(ClimbChannel.UP) < -1.5F, "and stays below the edge");

        List<Box> lowRoof = wall(2);

        lowRoof.add(new Box(-1D, 2.5D, 1D, 2D, 9D, 2D));
        check(find(lowRoof, FEET, true) == null, "no easy climb without room on top");
        check(find(roof(3D), FEET, true).room() == ClimbPlan.CRAWLING, "one block of room is crawled into");
        check(find(roof(3.5D), FEET, true).room() == ClimbPlan.CROUCHING, "a low ceiling keeps the character bent");
        check(find(roof(4D), FEET, true).room() == ClimbPlan.STANDING, "two blocks of room are enough to stand");

        ClimbPlan old = ClimbPlan.parse("0.5000 3.0000 1.0000 0 0.000 -3.000 0.600 0.00 0 1 1 1 0.000 0.000 0.300 0.300 0.900 0.900 268435455 7");

        check(old != null && old.hang() && old.open() && !old.isOver(), "films from the first step still load");
    }

    private static void checkLegs()
    {
        List<Box> right = wall(2);
        List<Box> both = wall(2);
        List<Box> beside = wall(2);

        right.add(new Box(-1D, 2D, 1D, 0D, 3D, 2D));
        both.add(new Box(-1D, 2D, 1D, 0D, 3D, 2D));
        both.add(new Box(1D, 2D, 1D, 2D, 3D, 2D));
        beside.add(new Box(1D, 1D, 0D, 2D, 2D, 1D));

        check(planted(find(wall(2), FEET, true)) == 1, "the right leg goes over when it is free");
        check(planted(find(wall(2), FEET, false)) == -1, "the left leg goes over when it is free");
        check(planted(find(right, FEET, true)) == -1, "a block on the right sends the left leg");
        check(planted(find(right, FEET, false)) == -1, "the free leg goes at once");
        check(planted(find(both, FEET, true)) == 0, "with blocks on both sides the arms pull");
        check(find(beside, FEET, false).leftStop() > 0F, "a block beside stops the leg on its way");
        check(length(find(right, FEET, true)) > length(find(right, FEET, false)), "the wrong leg costs time");

        ClimbPlan bump = find(right, FEET, true);
        ClimbTimeline timeline = bump.timeline();
        float most = -Float.MAX_VALUE;

        for (float t = timeline.getLeg(); t < timeline.getLeg() + 20F; t += 0.25F)
        {
            most = Math.max(most, bump.frame(timeline.toProgress(t)).get(ClimbChannel.UP));
        }

        check(most < -0.85F, "the body does not rise while the leg is blocked, got " + most);
    }

    private static int planted(ClimbPlan plan)
    {
        float right = 0F;
        float left = 0F;

        for (float p = ClimbPlan.LEG_PROGRESS; p < 1F; p += 0.002F)
        {
            ClimbFrame frame = plan.frame(p);

            if (frame.get(ClimbChannel.UP) < -0.3F && frame.get(ClimbChannel.RIGHT_FOOT_OUT) < 0F)
            {
                right = Math.max(right, frame.get(ClimbChannel.RIGHT_FOOT_SIDE));
            }

            if (frame.get(ClimbChannel.UP) < -0.3F && frame.get(ClimbChannel.LEFT_FOOT_OUT) < 0F)
            {
                left = Math.max(left, -frame.get(ClimbChannel.LEFT_FOOT_SIDE));
            }
        }

        return right > 0.3F ? 1 : left > 0.3F ? -1 : 0;
    }

    private static void checkDirections()
    {
        for (Direction facing : new Direction[] {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST})
        {
            Vec3d feet = new Vec3d(10.5D, 64D, -20.5D);
            Vec3d wall = feet.add(facing.getOffsetX(), 0D, facing.getOffsetZ());
            List<Box> boxes = new ArrayList<>();

            boxes.add(new Box(0D, 63D, -30D, 20D, 64D, -10D));
            boxes.add(new Box(wall.x - 0.5D, 64D, wall.z - 0.5D, wall.x + 0.5D, 66D, wall.z + 0.5D));

            ClimbPlan plan = ClimbProbe.find(boxes, feet, facing, facing.asRotation() + 20F, true, 5);

            check(plan != null, "a single pillar is climbed to the " + facing);

            Vector3d start = plan.frame(0F).position();
            Vector3d end = plan.frame(1F).position();

            check(start.distance(feet.x, feet.y, feet.z) < 0.001D, "the climb starts at the feet, facing " + facing);
            check(Math.abs(end.y - 66D) < 0.001D && Math.hypot(end.x - wall.x, end.z - wall.z) < 0.2D, "the climb ends on the pillar, facing " + facing);
            check(plan.hand(true) > 0F && plan.hand(false) > 0F, "both hands find the edge of a pillar");
        }
    }

    private static void checkMotion()
    {
        Vec3d close = new Vec3d(0.5D, 0D, 0.8D);

        for (int seed = 0; seed < 24; seed++)
        {
            boolean right = seed % 4 > 1;

            checkMoves(wall(4), ClimbProbe.find(wall(4), FEET, Direction.SOUTH, 15F, right, seed), seed);
            checkMoves(roof(3D), ClimbProbe.find(roof(3D), FEET, Direction.SOUTH, 15F, right, seed), seed);
            checkMoves(roof(3.5D), ClimbProbe.find(roof(3.5D), FEET, Direction.SOUTH, 15F, right, seed), seed);

            List<Box> step = wall(1);

            step.add(new Box(-1D, 0D, 2D, 2D, 1D, 5D));
            checkMoves(step, ClimbProbe.find(step, FEET, Direction.SOUTH, 15F, right, seed), seed);
            checkMoves(wall(1), ClimbProbe.find(wall(1), FEET, Direction.SOUTH, 15F, right, seed), seed);

            for (double height : new double[] {1D, 1.5D, 2D, 3D, 4D})
            {
                List<Box> boxes = thin(height);

                if (seed % 3 == 2)
                {
                    boxes.add(new Box(-1D, height, 1.4D, 0D, height + 1D, 1.6D));
                    boxes.add(new Box(1D, height, 1.4D, 2D, height + 1D, 1.6D));
                }

                checkMoves(boxes, ClimbProbe.find(boxes, close, Direction.SOUTH, 15F, right, seed), seed);
            }
        }

        for (int seed = 0; seed < 40; seed++)
        {
            List<Box> boxes = wall(2 + seed % 2);

            if (seed % 3 > 0)
            {
                boxes.add(new Box(-1D, 2D + seed % 2, 1D, 0D, 3D + seed % 2, 2D));
            }

            if (seed % 5 > 2)
            {
                boxes.add(new Box(1D, 1D + seed % 2, 0D, 2D, 2D + seed % 2, 1D));
            }

            ClimbPlan plan = ClimbProbe.find(boxes, FEET, Direction.SOUTH, 15F, seed % 4 > 1, seed);

            checkMoves(boxes, plan, seed);
        }
    }

    private static double limit(ClimbPlan plan)
    {
        return plan.isOver() || plan.isHop() || plan.kind() == ClimbPlan.TALL || plan.shift() != null || plan.isClumsy() ? 0.085D : 0.045D;
    }

    private static void checkMoves(List<Box> boxes, ClimbPlan plan, int seed)
    {
        check(plan.equals(ClimbPlan.parse(plan.write())) || plan.write().equals(ClimbPlan.parse(plan.write()).write()), "the plan survives writing");

        ClimbTimeline timeline = plan.timeline();
        Vector3d[] before = null;

        for (float t = 0F; t <= timeline.getLength(); t += 0.1F)
        {
            ClimbFrame frame = plan.frame(timeline.toProgress(t));
            Vector3d[] now = {frame.position(), frame.hand(true), frame.hand(false), frame.foot(true, t), frame.foot(false, t)};

            check(Math.abs(timeline.toTicks(timeline.toProgress(t)) - t) < 0.01F, "progress and ticks agree");

            for (int i = 0; i < now.length; i++)
            {
                check(before == null || before[i].distance(now[i]) < limit(plan), "no jump of part " + i + " at " + t + " with seed " + seed + ", moved " + (before == null ? 0D : before[i].distance(now[i])));

                if (i > 2)
                {
                    Vector3d foot = now[i];

                    for (Box box : boxes)
                    {
                        check(!box.contract(0.03D).contains(foot.x, foot.y, foot.z), "foot " + i + " goes into a block at " + t + " with seed " + seed);
                    }
                }
            }

            before = now;
        }
    }

    private static void checkShifts()
    {
        for (int seed = 0; seed < 24; seed++)
        {
            boolean right = seed % 2 == 0;
            double own = right ? -1D : 1D;
            List<Box> inner = wall(3);
            List<Box> outer = floor();
            List<Box> uneven = floor();

            inner.add(new Box(0.5D + own - 0.5D, 0D, 0D, 0.5D + own + 0.5D, 3D, 1D));
            outer.add(new Box(0D, 0D, 1D, 1D, 3D, 2D));
            uneven.add(new Box(0D, 0D, 1D, 1D, 3D, 2D));
            uneven.add(new Box(0.5D + own - 0.5D, 0D, 1D, 0.5D + own + 0.5D, 3.5D, 2D));

            check(walk(wall(3), right, 2, seed).shift().corner() == ClimbShift.STRAIGHT, "a long edge is followed sideways");
            check(walk(inner, right, 1, seed).shift().corner() == ClimbShift.INNER, "a wall beside leads around the inner corner");
            check(walk(outer, right, 2, seed).shift().corner() == ClimbShift.OUTER, "the end of the wall leads around the outer corner");
            check(walk(wall(2), right, 1, seed).hang(), "a low wall is followed sideways too");
            check(Math.abs(walk(uneven, right, 2, seed).y() - 3.5D) < 0.001D, "a slab beside is reached from below");
            check(walk(outer, right, 9, seed) != null, "a pillar can be circled");
        }

        List<Box> blocked = wall(3);

        blocked.add(new Box(-1D, 0D, 0D, 0D, 9D, 1D));
        check(ClimbProbe.shift(blocked, find(blocked, FEET, true), true, 3) == null, "a tall wall beside stops the hands");

        List<Box> four = wall(4);
        ClimbPlan tall = find(four, FEET, true);

        check(ClimbProbe.shift(four, tall, false, 3).kind() == ClimbPlan.TALL, "moving sideways keeps the height of the climb");
    }

    private static void checkRises()
    {
        for (int seed = 0; seed < 24; seed++)
        {
            boolean right = seed % 2 == 0;

            for (int i = 0; i < 12; i++)
            {
                int rise = i % 4 + 1;
                int height = 2 + i / 4;
                Vec3d feet = new Vec3d(0.5D + 0.018D * (seed - 12), 0D, 0.65D);
                List<Box> flat = wall(height);
                List<Box> inner = wall(height);
                double x = right ? -1D : 1D;

                flat.add(new Box(x, height, 1D, x + 1D, height + rise, 2D));
                inner.add(new Box(x, 0D, 0D, x + 1D, height + rise, 1D));

                for (List<Box> boxes : List.of(flat, inner))
                {
                    ClimbPlan plan = find(boxes, feet, right);
                    ClimbPlan next = null;

                    for (int step = 0; step < 6 && (next == null || next.rise() < 0.6F); i++)
                    {
                        next = ClimbProbe.shift(boxes, plan, right, seed + step);

                        if (next == null)
                        {
                            break;
                        }

                        checkJoin(plan, next);
                        checkMoves(boxes, next, seed);
                        checkMoves(boxes, next.with(ClimbPlan.SLICK), seed);
                        plan = next;
                    }

                    check((next != null) == (rise < 4), "a rise of " + rise + " from " + height + " is " + (rise < 4 ? "climbed" : "refused"));
                    check(next == null || Math.abs(next.y() - height - rise) < 0.001D, "the hands end on the higher edge");
                }
            }
        }
    }

    private static void checkJoin(ClimbPlan plan, ClimbPlan next)
    {
        ClimbFrame before = plan.frame(plan.timeline().toProgress(plan.timeline().getGrab()));

        check(before.position().distance(next.frame(0F).position()) < 0.01D && before.hand(true).distance(next.frame(0F).hand(true)) < 0.01D, "the next hold starts where the last one ended");
    }

    private static void checkLostHold()
    {
        for (int seed = 0; seed < 24; seed++)
        {
            boolean lost = seed % 2 == 0;
            double x = lost ? -1D : 1D;
            List<Box> boxes = wall(3);
            ClimbPlan plan = ClimbProbe.find(boxes, new Vec3d(0.5D + x * 0.35D, 0D, 0.4D), Direction.SOUTH, 0F, true, seed);
            float progress = 0.3F + 0.19F * (seed / 24F);

            boxes.removeIf((box) -> box.minX == x && box.maxY == 3D && box.minZ == 1D);

            ClimbPlan next = ClimbProbe.regrip(boxes, plan, progress, lost, seed);

            check(next != null && next.equals(ClimbPlan.parse(next.write())) || next != null && next.write().equals(ClimbPlan.parse(next.write()).write()), "the other hand holds on");
            check(plan.frame(progress).position().distance(next.frame(0F).position()) < 0.01D && plan.frame(progress).foot(true, 0F).distance(next.frame(0F).foot(true, 0F)) < 0.01D, "the fall starts from the pose before, " + plan.write() + " then " + next.write() + " moved " + plan.frame(progress).position().distance(next.frame(0F).position()));
            checkMoves(boxes, next, seed);

            boxes.removeIf((box) -> box.maxY == 3D && box.minZ == 1D);
            check(ClimbProbe.regrip(boxes, plan, progress, lost, seed) == null, "without any hold the character falls");
        }
    }

    private static void checkTired()
    {
        ClimbPlan plan = find(wall(3), FEET, true);
        ClimbFrame rest = plan.frame(plan.timeline().toProgress(plan.timeline().getGrab()));
        float right = 0F;
        float left = 0F;

        for (float time = 0F; time < 150F; time += 0.5F)
        {
            ClimbFrame frame = rest.tire(1F, time);
            float a = (float) frame.hand(true).distance(rest.hand(true));
            float b = (float) frame.hand(false).distance(rest.hand(false));

            check(Math.min(a, b) < 0.01F, "one hand always holds on");
            right = Math.max(right, a);
            left = Math.max(left, b);
        }

        check(right > 0.5F && left > 0.5F, "both hands get their rest");
        check(rest.tire(0F, 30F) == rest, "a fresh character hangs still");

        for (int seed = 0; seed < 24; seed++)
        {
            for (int height = 2; height <= 4; height++)
            {
                ClimbPlan wet = ClimbProbe.find(wall(height), FEET, Direction.SOUTH, 0F, true, seed).with(ClimbPlan.SLICK);

                checkMoves(wall(height), wet, seed);
            }

            checkMoves(thin(1.5D), ClimbProbe.find(thin(1.5D), new Vec3d(0.5D, 0D, 0.8D), Direction.SOUTH, 0F, true, seed).with(ClimbPlan.CLUMSY), seed);
        }
    }

    private static ClimbPlan walk(List<Box> boxes, boolean right, int steps, int seed)
    {
        ClimbPlan plan = ClimbProbe.find(boxes, FEET, Direction.SOUTH, 0F, right, seed);

        for (int i = 0; i < steps; i++)
        {
            ClimbPlan next = ClimbProbe.shift(boxes, plan, right, seed + i);

            check(next != null, "step " + i + " finds a hold with seed " + seed + (right ? " to the right" : " to the left"));

            float grab = plan.timeline().getGrab();
            ClimbFrame before = plan.frame(plan.timeline().toProgress(grab));
            ClimbFrame after = next.frame(0F);
            Vector3d[] a = {before.position(), before.hand(true), before.hand(false), before.foot(true, 0F), before.foot(false, 0F)};
            Vector3d[] b = {after.position(), after.hand(true), after.hand(false), after.foot(true, 0F), after.foot(false, 0F)};

            for (int j = 0; j < a.length; j++)
            {
                check(a[j].distance(b[j]) < 0.01D, "part " + j + " goes on where the last step ended, moved " + a[j].distance(b[j]));
            }

            check(Math.abs(Math.IEEEremainder(before.yaw() - after.yaw(), 360D)) < 0.01D, "the body keeps its direction");
            checkMoves(boxes, next, seed);

            plan = next;
        }

        return plan;
    }

    private static void checkShiftFilm()
    {
        List<Box> boxes = wall(3);
        ClimbPlan first = find(boxes, FEET, true);
        ClimbPlan second = ClimbProbe.shift(boxes, first, true, 5);
        ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
        StubEntity actor = new StubEntity(null);
        int grab = (int) Math.ceil(first.timeline().getGrab());

        for (int tick = 0; tick < grab + 60; tick++)
        {
            ClimbPlan plan = tick <= grab ? first : second;
            ClimbTimeline timeline = plan.timeline();
            float progress = timeline.toProgress(Math.min(tick <= grab ? tick : tick - grab - 1, timeline.getGrab()));
            Vector3d place = plan.frame(progress).position();

            actor.setPosition(place.x, place.y, place.z);
            actor.getClimb().recorded = plan.write();
            actor.getClimb().recordedProgress = progress;
            keyframes.record(tick, actor, null);
        }

        keyframes.compressItemChannels();

        Vector3d last = null;

        for (float tick = 0F; tick < grab + 58F; tick += 0.1F)
        {
            Climb.State state = Climb.sample(keyframes.climb, keyframes.climbProgress, keyframes.climbTired, tick);
            Vector3d hand = state.plan().frame(state.progress()).hand(true);

            check(last == null || last.distance(hand) < 0.1D, "the hand does not jump between two steps at " + tick);
            last = hand;
        }
    }

    private static void checkFilm()
    {
        ClimbPlan plan = find(wall(3), FEET, true);
        ClimbTimeline timeline = plan.timeline();
        ReplayKeyframes keyframes = new ReplayKeyframes("keyframes");
        StubEntity actor = new StubEntity(null);
        int length = (int) Math.ceil(timeline.getLength());
        int start = 10;

        for (int tick = 0; tick < start + length + 30; tick++)
        {
            boolean climbs = tick >= start && tick < start + length;
            float progress = timeline.toProgress(Math.max(0F, Math.min(tick - start, timeline.getLength())));
            Vector3d place = plan.frame(progress).position();

            actor.setPosition(place.x, place.y, place.z);
            actor.getClimb().recorded = climbs ? plan.write() : "";
            actor.getClimb().recordedProgress = progress;
            keyframes.record(tick, actor, null);
        }

        keyframes.compressItemChannels();

        check(keyframes.climb.getKeyframes().size() == 2, "one key for the start and one for the end, got " + keyframes.climb.getKeyframes().size());

        StubEntity shown = new StubEntity(null);

        for (float tick = 0F; tick < start + length + 20; tick += 0.5F)
        {
            keyframes.apply(tick, shown);

            Vector3d place = plan.frame(timeline.toProgress(Math.max(0F, Math.min(tick - start, timeline.getLength())))).position();

            check(place.distance(shown.getX(), shown.getY(), shown.getZ()) < 0.02D, "the film shows the recorded place at " + tick);
        }

        float middle = start + timeline.getLeg();

        keyframes.climbProgress.getKeyframes().forEach((key) -> key.setValue(0.5D));
        keyframes.apply(middle + 15F, shown);
        check(Math.abs(shown.getY() - plan.frame(0.5F).position().y) < 0.001D, "holding the progress holds the character");

        check(Climb.sample(keyframes.climb, keyframes.climbProgress, keyframes.climbTired, start - 1F).weight() == 0F, "no climb before the start");
        check(Climb.sample(keyframes.climb, keyframes.climbProgress, keyframes.climbTired, middle).weight() == 1F, "a full climb in the middle");
        check(Climb.sample(keyframes.climb, keyframes.climbProgress, keyframes.climbTired, start + length + 2F).weight() < 1F, "the pose fades after the end");
        check(Climb.sample(keyframes.climb, keyframes.climbProgress, keyframes.climbTired, start + length + 9F).weight() == 0F, "nothing is left later");

        ReplayKeyframes loaded = new ReplayKeyframes("keyframes");

        loaded.fromData(keyframes.toData());
        check(plan.write().equals(loaded.climb.interpolate(middle, "")), "the climb survives saving");
    }

    private static float length(ClimbPlan plan)
    {
        return plan.timeline().getLength();
    }

    private static ClimbPlan find(List<Box> boxes, Vec3d feet, boolean rightFirst)
    {
        return ClimbProbe.find(boxes, feet, Direction.SOUTH, 0F, rightFirst, 7);
    }

    private static List<Box> floor()
    {
        List<Box> boxes = new ArrayList<>();

        boxes.add(new Box(-4D, -1D, -4D, 5D, 0D, 5D));

        return boxes;
    }

    private static List<Box> wall(int height)
    {
        List<Box> boxes = floor();

        for (int x = -1; x <= 1; x++)
        {
            for (int y = 0; y < height; y++)
            {
                boxes.add(new Box(x, y, 1D, x + 1D, y + 1D, 2D));
            }
        }

        return boxes;
    }

    private static List<Box> thin(double height)
    {
        List<Box> boxes = floor();

        boxes.add(new Box(-1D, 0D, 1.4D, 2D, height, 1.6D));

        return boxes;
    }

    private static List<Box> roof(double bottom)
    {
        List<Box> boxes = wall(2);

        boxes.add(new Box(-1D, bottom, 1D, 2D, bottom + 6D, 2D));

        return boxes;
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }
}
