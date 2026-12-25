package mchorse.bbs_mod.climb;

import java.util.ArrayList;
import java.util.List;

public class ClimbTimeline
{
    private static final float HANG = ClimbPlan.HANG_UP;
    private static final float CHEST = -0.98F;
    private static final float STANCE = 0.12F;
    private static final float SOLE = 0.07F;
    private static final float PALM = 0.06F;
    private static final float SWING = 0.58F;
    private static final float PLANT = 0.4F;
    private static final float FOOT = 0.12F;
    private static final float LANDING = -0.36F;
    private static final float UNEVEN = 0.6F;
    private static final float REACH_UP = 1.2F;

    private final ClimbPlan plan;
    private final List<Key> keys = new ArrayList<>();
    private final float[] now = new float[ClimbChannel.COUNT];
    private final float[][] slopes;

    private float grab;
    private float leg;
    private float loose;

    private float time;

    ClimbTimeline(ClimbPlan plan)
    {
        this.plan = plan;

        this.start();

        if (plan.shift() != null)
        {
            this.shift(plan.shift());
        }
        else if (plan.isJump())
        {
            this.crouch();
        }
        else if (plan.kind() == ClimbPlan.TALL)
        {
            this.runUp();
        }
        else if (plan.hang())
        {
            this.catchEdge();
        }
        else
        {
            this.hop();
        }

        this.grab = this.time;

        if (plan.open() && plan.hang())
        {
            this.walkUp();
        }

        this.leg = this.time;
        this.loose = Float.MAX_VALUE;

        if (plan.isVault())
        {
            this.loose = this.time;
            this.vault();
        }
        else if (plan.isHop())
        {
            this.loose = this.time;
            this.hopOn();
        }
        else if (plan.room() == ClimbPlan.CRAWLING)
        {
            this.crawlIn();
        }
        else if (plan.open())
        {
            this.climbOver();
        }

        this.slopes = this.slopes();
    }

    public float getGrab()
    {
        return this.grab;
    }

    public float getLeg()
    {
        return this.leg;
    }

    public float getLoose()
    {
        return this.loose;
    }

    public float getLength()
    {
        return this.time;
    }

    public float toTicks(float progress)
    {
        float part = ClimbPlan.LEG_PROGRESS;

        return progress <= part ? progress / part * this.leg : this.leg + (progress - part) / (1F - part) * (this.time - this.leg);
    }

    public float toProgress(float ticks)
    {
        float part = ClimbPlan.LEG_PROGRESS;

        return ticks <= this.leg ? ticks / this.leg * part : part + (ticks - this.leg) / (this.time - this.leg) * (1F - part);
    }

    private void start()
    {
        this.set(ClimbChannel.OUT, this.plan.fromOut()).set(ClimbChannel.UP, this.plan.fromUp()).set(ClimbChannel.SIDE, this.plan.fromSide()).set(ClimbChannel.TURN, 1F);

        for (boolean right : new boolean[] {true, false})
        {
            float own = right ? 1F : -1F;

            this.hand(right, 0F, PALM, this.plan.grip());
            this.foot(right, this.plan.fromSide() * own + STANCE, this.plan.fromUp(), this.plan.fromOut(), 0F);
        }

        this.key(0F);
    }

    private void crouch()
    {
        float walk = Math.max(this.plan.fromOut() - 0.45F, 0F);

        this.set(ClimbChannel.WEIGHT, 1F).set(ClimbChannel.TURN, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.OUT, 0.42F)
            .set(ClimbChannel.SINK, -0.26F).set(ClimbChannel.PITCH, 16F).set(ClimbChannel.NOD, -18F);
        this.hands(0.2F, PALM, this.plan.grip());
        this.feet(STANCE, this.plan.fromUp(), 0.4F, 0F);
        this.key(5F + walk * 9F);
    }

    private void leap(float up, float ticks)
    {
        this.set(ClimbChannel.WEIGHT, 1F).set(ClimbChannel.TURN, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.OUT, 0.36F)
            .set(ClimbChannel.UP, up).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 2F).set(ClimbChannel.NOD, -14F);
        this.hands(1F, PALM, this.plan.grip());
        this.foot(true, STANCE, up + 0.02F, 0.44F, 0F);
        this.foot(false, STANCE, up + 0.1F, 0.4F, 0F);
        this.key(ticks);
    }

    private void catchEdge()
    {
        if (!this.plan.airborne())
        {
            this.crouch();
        }

        this.leap(HANG + 0.04F, this.plan.airborne() ? 4F : 6F);

        this.set(ClimbChannel.UP, HANG - 0.03F).set(ClimbChannel.OUT, 0.33F).set(ClimbChannel.PITCH, -4F).set(ClimbChannel.LOOSE, 0.6F).set(ClimbChannel.STRAIN, 0.5F);
        this.foot(true, STANCE, HANG + 0.03F, 0.6F, 0F);
        this.foot(false, STANCE + 0.03F, HANG + 0.05F, 0.55F, 0F);
        this.key(5F);

        this.set(ClimbChannel.UP, HANG).set(ClimbChannel.OUT, 0.31F).set(ClimbChannel.PITCH, 0F).set(ClimbChannel.LOOSE, 1F).set(ClimbChannel.STRAIN, 0.1F);
        this.foot(true, STANCE, HANG + 0.03F, 0.27F, 0F);
        this.foot(false, STANCE + 0.02F, HANG + 0.05F, 0.3F, 0F);
        this.key(6F);

        if (this.plan.isSlick())
        {
            this.slide(this.plan.random(61) < 0.5F);
        }

        this.settle(5F);
    }

    private void settle(float ticks)
    {
        this.set(ClimbChannel.UP, HANG).set(ClimbChannel.LOOSE, 1F).set(ClimbChannel.STRAIN, 0.1F).set(ClimbChannel.NOD, -14F).set(ClimbChannel.GLANCE, 0F).set(ClimbChannel.ROLL, 0F);
        this.hands(1F, PALM, this.plan.grip());
        this.place(0F, ClimbPlan.HANG_OUT, 0F, HANG, 0F);
        this.set(ClimbChannel.REST, 1F);
        this.key(ticks);
        this.set(ClimbChannel.REST, 0F);
    }

    private void slide(boolean right)
    {
        float own = right ? 1F : -1F;
        float grip = this.plan.grip();

        this.set(ClimbChannel.UP, HANG - 0.08F).set(ClimbChannel.ROLL, own * 10F).set(ClimbChannel.STRAIN, 1F).set(ClimbChannel.GLANCE, own * 16F);
        this.grab(right, this.side(right) + own * 0.05F, 0.16F);
        this.set(ClimbChannel.RIGHT_HAND_UP.of(right), -0.14F);
        this.key(3F);

        this.set(ClimbChannel.ROLL, own * 5F);
        this.carry(right, this.side(right), grip);
        this.key(3F);

        this.set(ClimbChannel.UP, HANG - 0.02F).set(ClimbChannel.ROLL, 0F);
        this.hand(right, 1F, PALM, grip);
        this.key(2.5F);
    }

    private void place(float side, float out, float turn, float up, float swing)
    {
        double angle = Math.toRadians(this.plan.fromTurn() * turn);
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);

        this.set(ClimbChannel.SIDE, side).set(ClimbChannel.OUT, out).set(ClimbChannel.TURN, turn).set(ClimbChannel.UP, up);

        for (boolean right : new boolean[] {true, false})
        {
            float own = right ? 1F : -1F;
            float across = own * STANCE + swing - (right ? 0F : 0.02F);
            float behind = right ? 0.07F : 0.09F;

            this.foot(right, (side + across * cos - behind * sin) * own, up + (right ? 0.02F : 0.04F), out + across * sin + behind * cos, 0F);
        }
    }

    private void shift(ClimbShift shift)
    {
        if (shift.corner() == ClimbShift.LOST)
        {
            this.lose(shift.right());

            return;
        }

        boolean lead = shift.right();
        float own = shift.own();
        float side = this.plan.fromSide();
        float out = this.plan.fromOut();
        float up = this.plan.fromUp();
        float slow = shift.corner() == ClimbShift.STRAIGHT ? 1F : 1.7F;

        this.keys.clear();
        this.set(ClimbChannel.WEIGHT, 1F).set(ClimbChannel.LOOSE, 1F).set(ClimbChannel.STRAIN, 0.1F).set(ClimbChannel.NOD, -14F).set(ClimbChannel.REST, 1F);
        this.place(side, out, 1F, up, 0F);
        this.holdOld(shift, true);
        this.holdOld(shift, false);
        this.load();
        this.key(0F);
        this.set(ClimbChannel.REST, 0F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 0F).set(ClimbChannel.LOOSE, 1F);

        if (this.plan.rise() > UNEVEN)
        {
            this.rise(lead, own);

            return;
        }

        if (shift.corner() == ClimbShift.OUTER)
        {
            this.turnOuter(lead, own);

            return;
        }

        this.set(ClimbChannel.STRAIN, 0.6F).set(ClimbChannel.ROLL, own * 5F).set(ClimbChannel.GLANCE, own * 18F);
        this.place(side * 0.75F, out + (ClimbPlan.HANG_OUT - out) * 0.25F, 0.8F, HANG + (up - HANG) * 0.75F, -own * 0.03F);
        this.carry(lead, this.side(lead), this.plan.grip());
        this.key(3F * slow);

        this.set(ClimbChannel.ROLL, own * 3F);
        this.place(side * 0.55F, out + (ClimbPlan.HANG_OUT - out) * 0.45F, 0.55F, HANG + (up - HANG) * 0.5F, -own * 0.07F);
        this.hand(lead, 1F, PALM, this.plan.grip());
        this.key(2.5F * slow);

        this.set(ClimbChannel.ROLL, -own * 5F);
        this.place(side * 0.2F, out + (ClimbPlan.HANG_OUT - out) * 0.8F, 0.2F, HANG + (up - HANG) * 0.2F, -own * 0.04F);
        this.carry(!lead, this.side(!lead), this.plan.grip());
        this.key(3F * slow);

        this.set(ClimbChannel.ROLL, -own * 2F).set(ClimbChannel.GLANCE, own * 8F);
        this.place(own * 0.01F, ClimbPlan.HANG_OUT, 0F, HANG, own * 0.05F);
        this.hand(!lead, 1F, PALM, this.plan.grip());
        this.key(2.5F * slow);

        if (this.plan.isSlick() && this.plan.random(60) < 0.35F)
        {
            this.slide(lead);
        }

        this.settle(3F);
    }

    private float[] old(float side, float out)
    {
        double angle = Math.toRadians(this.plan.fromTurn());
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);

        out -= ClimbPlan.HANG_OUT;

        return new float[] {this.plan.fromSide() + side * cos - out * sin, this.plan.fromOut() + side * sin + out * cos};
    }

    private void stepOld(boolean right, float side, float up, float out, float knee)
    {
        float[] place = this.old(side, out);

        this.foot(right, right ? place[0] : -place[0], up, place[1], knee);
    }

    private void rise(boolean lead, float own)
    {
        float edge = -this.plan.rise();
        float grip = this.plan.grip();
        float[] body = this.old(0F, 0.39F);

        this.set(ClimbChannel.LOOSE, 0.3F).set(ClimbChannel.STRAIN, 0.6F).set(ClimbChannel.PITCH, 5F).set(ClimbChannel.NOD, -20F).set(ClimbChannel.GLANCE, own * 16F).set(ClimbChannel.ROLL, -own * 4F);
        this.place(body[0], body[1], 1F, edge + HANG + 0.05F, 0F);
        this.stepOld(!lead, -own * 0.17F, edge - 1.2F, 0.3F, 0.75F);
        this.key(3.5F);

        this.stepOld(!lead, -own * 0.17F, edge - 1.12F, SOLE, 0.85F);
        this.key(2.5F);

        this.set(ClimbChannel.STRAIN, 0.9F).set(ClimbChannel.ROLL, own * 5F).set(ClimbChannel.UP, edge + CHEST - 0.1F).set(ClimbChannel.LOOSE, 0F);
        this.stepOld(lead, own * 0.12F, edge + CHEST - 0.05F, 0.36F, 0F);
        this.key(6F);

        if (this.plan.rise() <= REACH_UP)
        {
            this.reachUp(lead, own, edge, grip);
        }
        else
        {
            this.leapUp(lead, own, edge, grip);
        }

        this.set(ClimbChannel.PITCH, 0F);
        this.settle(5F);
    }

    private void reachUp(boolean lead, float own, float edge, float grip)
    {
        float side = this.get(ClimbChannel.SIDE);
        float out = this.get(ClimbChannel.OUT);
        float up = Math.max(edge + CHEST, HANG - 0.14F);

        this.place(side * 0.75F, out + (ClimbPlan.HANG_OUT + 0.05F - out) * 0.25F, 0.75F, (this.get(ClimbChannel.UP) + up) * 0.5F, 0F);
        this.carry(lead, this.side(lead), grip);
        this.key(3.5F);

        this.set(ClimbChannel.ROLL, -own * 9F).set(ClimbChannel.LOOSE, 0.5F);
        this.place(side * 0.5F, out + (ClimbPlan.HANG_OUT + 0.05F - out) * 0.5F, 0.5F, up, -own * 0.08F);
        this.hand(lead, 1F, PALM, grip);
        this.key(3F);

        this.set(ClimbChannel.ROLL, -own * 12F).set(ClimbChannel.LOOSE, 1F);
        this.place(side * 0.1F, ClimbPlan.HANG_OUT + 0.02F, 0.15F, HANG - 0.1F, -own * 0.03F);
        this.carry(!lead, this.side(!lead), grip);
        this.key(5F);

        this.set(ClimbChannel.ROLL, own * 3F);
        this.place(own * 0.02F, ClimbPlan.HANG_OUT, 0F, HANG - 0.03F, own * 0.05F);
        this.hand(!lead, 1F, PALM, grip);
        this.key(3.5F);
    }

    private void leapUp(boolean lead, float own, float edge, float grip)
    {
        float[] body = this.old(-own * 0.06F, 0.34F);
        float[] palm = this.old(own * 0.12F, 0.08F);

        this.set(ClimbChannel.UP, edge - 0.62F).set(ClimbChannel.SIDE, body[0]).set(ClimbChannel.OUT, body[1]).set(ClimbChannel.PITCH, 24F).set(ClimbChannel.ROLL, own * 9F).set(ClimbChannel.NOD, -8F);
        this.stepOld(!lead, -own * 0.3F, edge + 0.12F, 0.2F, 0.9F);
        this.key(5F);

        this.stepOld(!lead, -own * 0.28F, edge, -0.08F, 0.9F);
        this.key(3F);

        this.set(ClimbChannel.UP, edge - 0.3F).set(ClimbChannel.PITCH, 30F).set(ClimbChannel.ROLL, 0F);
        this.stepOld(lead, -own * 0.02F, edge + 0.1F, 0.18F, 0.5F);
        this.grab(!lead, this.get(ClimbChannel.RIGHT_HAND_SIDE.of(!lead)), this.get(ClimbChannel.RIGHT_HAND_OUT.of(!lead)));
        this.set(ClimbChannel.RIGHT_HAND_UP.of(!lead), edge + PALM).set(ClimbChannel.RIGHT_HAND.of(!lead), 0.6F).set(ClimbChannel.RIGHT_HAND.of(lead), 0.5F);
        this.key(6F);

        body = this.old(-own * 0.12F, 0.2F);

        this.set(ClimbChannel.UP, edge).set(ClimbChannel.SIDE, body[0]).set(ClimbChannel.OUT, body[1]).set(ClimbChannel.PITCH, 8F).set(ClimbChannel.NOD, -30F).set(ClimbChannel.STRAIN, 0.4F);
        this.stepOld(lead, -own * 0.02F, edge, -0.06F, 0.1F);
        this.grab(lead, palm[0], palm[1]);
        this.set(ClimbChannel.RIGHT_HAND_UP.of(lead), edge + 1.3F).set(ClimbChannel.RIGHT_HAND.of(!lead), 0F);
        this.key(6F);

        this.set(ClimbChannel.SINK, -0.28F).set(ClimbChannel.PITCH, 18F).set(ClimbChannel.TURN, 0.7F).set(ClimbChannel.RIGHT_HAND.of(lead), 0.3F);
        this.key(5F);

        this.set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 0F).set(ClimbChannel.ROLL, -own * 8F).set(ClimbChannel.STRAIN, 1F).set(ClimbChannel.LOOSE, 0.5F);
        this.place(this.get(ClimbChannel.SIDE) * 0.35F, ClimbPlan.HANG_OUT + 0.05F, 0.2F, HANG - 0.12F, -own * 0.1F);
        this.hand(lead, 1F, PALM, grip);
        this.hand(!lead, 0.3F, PALM + 0.1F, 0.1F);
        this.key(6F);

        this.set(ClimbChannel.ROLL, -own * 15F).set(ClimbChannel.LOOSE, 1F);
        this.place(own * 0.07F, ClimbPlan.HANG_OUT + 0.02F, 0F, HANG - 0.16F, own * 0.1F);
        this.key(5F);

        this.set(ClimbChannel.ROLL, own * 4F);
        this.place(-own * 0.02F, ClimbPlan.HANG_OUT, 0F, HANG - 0.04F, -own * 0.03F);
        this.hand(!lead, 1F, PALM, grip);
        this.key(5F);
    }

    private void load()
    {
        String[] values = this.plan.pose().split(",");

        for (int i = 0; i < this.now.length && values.length == this.now.length; i++)
        {
            this.now[i] = Float.parseFloat(values[i]);
        }
    }

    private void lose(boolean lost)
    {
        float own = lost ? 1F : -1F;
        float grip = this.plan.grip();

        this.keys.clear();
        this.load();
        this.key(0F);

        float side = this.get(ClimbChannel.SIDE);

        this.set(ClimbChannel.REST, 0F).set(ClimbChannel.STRAIN, 1F).set(ClimbChannel.LOOSE, 1F).set(ClimbChannel.PITCH, -4F).set(ClimbChannel.ROLL, own * 16F).set(ClimbChannel.GLANCE, own * 28F).set(ClimbChannel.NOD, 8F);
        this.place(side - own * 0.05F, 0.4F, 0F, HANG - 0.16F, own * 0.14F);
        this.grab(lost, side + own * 0.5F, 0.42F);
        this.set(ClimbChannel.RIGHT_HAND_UP.of(lost), -0.4F);
        this.key(6F);

        this.set(ClimbChannel.ROLL, own * 9F);
        this.place(side - own * 0.12F, 0.35F, 0F, HANG - 0.17F, -own * 0.1F);
        this.set(ClimbChannel.RIGHT_HAND_UP.of(lost), -0.55F);
        this.key(7F);

        this.set(ClimbChannel.ROLL, own * 13F).set(ClimbChannel.GLANCE, 0F).set(ClimbChannel.NOD, -16F);
        this.place(side * 0.6F, 0.36F, 0F, HANG - 0.12F, own * 0.07F);
        this.carry(lost, this.side(lost), grip);
        this.key(6F);

        this.set(ClimbChannel.ROLL, -own * 5F);
        this.place(side * 0.4F, 0.33F, 0F, HANG - 0.06F, 0F);
        this.hand(lost, 1F, PALM, grip);
        this.key(3F);

        this.place(side * 0.1F, 0.32F, 0F, HANG - 0.02F, 0F);
        this.carry(!lost, this.side(!lost), grip);
        this.key(3F);

        this.set(ClimbChannel.ROLL, 0F);
        this.hand(!lost, 1F, PALM, grip);
        this.key(2.5F);

        this.settle(5F);
    }

    private void turnOuter(boolean lead, float own)
    {
        float corner = this.plan.fromSide() + own * ClimbPlan.HANG_OUT;
        float out = this.plan.fromOut();
        float up = this.plan.fromUp();
        float grip = this.plan.grip();

        this.set(ClimbChannel.STRAIN, 0.6F).set(ClimbChannel.ROLL, own * 5F).set(ClimbChannel.GLANCE, own * 22F);
        this.place(corner - own * 0.36F, out * 0.6F, 0.9F, HANG + (up - HANG) * 0.85F, -own * 0.03F);
        this.carry(lead, corner + own * 0.13F, grip);
        this.key(3F);

        this.place(corner - own * 0.38F, out * 0.3F + 0.04F, 0.75F, HANG + (up - HANG) * 0.7F, -own * 0.06F);
        this.grab(lead, corner + own * 0.13F, grip);
        this.key(2.5F);

        this.set(ClimbChannel.ROLL, -own * 4F);
        this.place(corner - own * 0.32F, 0.24F, 0.55F, HANG + (up - HANG) * 0.5F, -own * 0.06F);
        this.carry(!lead, corner + own * 0.04F, -0.09F);
        this.key(3.5F);

        this.place(corner - own * 0.2F, 0.34F, 0.4F, HANG + (up - HANG) * 0.3F, -own * 0.04F);
        this.grab(!lead, corner + own * 0.04F, -0.09F);
        this.key(2.5F);

        this.set(ClimbChannel.ROLL, own * 5F).set(ClimbChannel.GLANCE, own * 12F);
        this.place(corner + own * 0.1F, 0.38F, 0.15F, HANG + (up - HANG) * 0.1F, own * 0.05F);
        this.carry(lead, this.side(lead), grip);
        this.key(3.5F);

        this.place(corner + own * 0.2F, 0.35F, 0.05F, HANG, own * 0.06F);
        this.hand(lead, 1F, PALM, grip);
        this.key(2.5F);

        this.set(ClimbChannel.ROLL, -own * 3F);
        this.place(own * 0.01F, ClimbPlan.HANG_OUT, 0F, HANG, own * 0.03F);
        this.carry(!lead, this.side(!lead), grip);
        this.key(2.5F);

        this.settle(3F);
    }

    private void holdOld(ClimbShift shift, boolean right)
    {
        float[] place = this.old(shift.hand(right) * (right ? 1F : -1F), shift.grip());

        this.set(ClimbChannel.RIGHT_HAND.of(right), shift.hand(right) == ClimbPlan.NONE ? 0F : 1F)
            .set(ClimbChannel.RIGHT_HAND_SIDE.of(right), place[0])
            .set(ClimbChannel.RIGHT_HAND_UP.of(right), this.plan.fromUp() - HANG + PALM)
            .set(ClimbChannel.RIGHT_HAND_OUT.of(right), place[1]);
    }

    private float side(boolean right)
    {
        return this.plan.hand(right) * (right ? 1F : -1F);
    }

    private void carry(boolean right, float side, float out)
    {
        float up = Math.max(this.get(ClimbChannel.RIGHT_HAND_UP.of(right)), PALM) + 0.1F;

        side = (this.get(ClimbChannel.RIGHT_HAND_SIDE.of(right)) + side) * 0.5F;
        out = (this.get(ClimbChannel.RIGHT_HAND_OUT.of(right)) + out) * 0.5F + 0.05F;

        this.grab(right, side, out);
        this.set(ClimbChannel.RIGHT_HAND.of(right), 0.9F).set(ClimbChannel.RIGHT_HAND_UP.of(right), up);
    }

    private void grab(boolean right, float side, float out)
    {
        this.set(ClimbChannel.RIGHT_HAND.of(right), 1F)
            .set(ClimbChannel.RIGHT_HAND_SIDE.of(right), side)
            .set(ClimbChannel.RIGHT_HAND_UP.of(right), PALM)
            .set(ClimbChannel.RIGHT_HAND_OUT.of(right), out);
    }

    private void runUp()
    {
        boolean right = this.plan.random(7) < 0.5F;
        float own = right ? 1F : -1F;

        if (!this.plan.airborne())
        {
            this.crouch();
            this.set(ClimbChannel.SINK, -0.36F).set(ClimbChannel.PITCH, 24F);
            this.key(4F);
        }

        this.set(ClimbChannel.WEIGHT, 1F).set(ClimbChannel.TURN, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.OUT, 0.42F)
            .set(ClimbChannel.UP, -3.15F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 8F).set(ClimbChannel.NOD, -24F);
        this.hands(0.5F, PALM, this.plan.grip());
        this.foot(right, STANCE + 0.02F, -3F, 0.24F, 0.3F);
        this.foot(!right, STANCE, -3.45F, 0.5F, 0F);
        this.key(5F);

        this.set(ClimbChannel.UP, -2.98F).set(ClimbChannel.OUT, 0.38F).set(ClimbChannel.ROLL, own * 5F);
        this.foot(right, STANCE + 0.02F, -3.02F, SOLE, 0.3F);
        this.foot(!right, STANCE, -3.05F, 0.4F, 0F);
        this.key(2.5F);

        this.set(ClimbChannel.UP, HANG - 0.14F).set(ClimbChannel.OUT, 0.33F).set(ClimbChannel.ROLL, own * 13F).set(ClimbChannel.PITCH, -3F).set(ClimbChannel.STRAIN, 1F);
        this.hand(!right, 1F, PALM, this.plan.grip());
        this.hand(right, 0.1F, PALM, this.plan.grip());
        this.foot(right, STANCE, -2.3F, 0.3F, 0F);
        this.foot(!right, STANCE, HANG - 0.05F, 0.38F, 0F);
        this.key(6F);

        this.set(ClimbChannel.UP, HANG - 0.18F).set(ClimbChannel.SIDE, -own * 0.09F).set(ClimbChannel.ROLL, own * 17F).set(ClimbChannel.LOOSE, 1F).set(ClimbChannel.GLANCE, own * 14F);
        this.foot(right, STANCE + 0.12F, HANG - 0.06F, 0.5F, 0F);
        this.foot(!right, STANCE + 0.02F, HANG - 0.02F, 0.44F, 0F);
        this.key(6F);

        this.set(ClimbChannel.SIDE, own * 0.05F).set(ClimbChannel.ROLL, own * 4F);
        this.hand(right, 0.35F, PALM + 0.1F, this.plan.grip());
        this.foot(right, STANCE - 0.02F, HANG - 0.04F, 0.36F, 0F);
        this.key(5F);

        this.set(ClimbChannel.UP, HANG - 0.02F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.ROLL, -own * 5F).set(ClimbChannel.OUT, 0.32F).set(ClimbChannel.GLANCE, 0F);
        this.hand(right, 1F, PALM, this.plan.grip());
        this.foot(right, STANCE, HANG + 0.03F, 0.42F, 0F);
        this.foot(!right, STANCE, HANG + 0.05F, 0.4F, 0F);
        this.key(4F);

        this.set(ClimbChannel.UP, HANG).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.PITCH, 0F);
        this.settle(6F);
    }

    private void hop()
    {
        float from = this.plan.fromUp();

        if (!this.plan.airborne())
        {
            this.crouch();
        }

        this.leap(Math.min(Math.max(from + 0.35F, -1.55F), CHEST), 5F);

        boolean right = this.plan.random(1) < 0.5F;

        this.set(ClimbChannel.UP, CHEST).set(ClimbChannel.OUT, 0.38F).set(ClimbChannel.PITCH, 14F).set(ClimbChannel.NOD, 0F);
        this.brace(right, CHEST - 0.3F);
        this.dangle(!right, CHEST, 0.34F);
        this.key(5F);
    }

    private void walkUp()
    {
        int steps = 3 + (int) (this.plan.random(2) * 2F);
        boolean right = this.plan.random(3) < 0.5F;
        boolean tired = this.plan.kind() == ClimbPlan.TALL;
        int slip = tired ? (int) (this.plan.random(8) * steps) : -1;
        float wobble = tired ? 2F : 1F;

        for (int i = 0; i < steps; i++)
        {
            float before = this.get(ClimbChannel.UP);
            float up = HANG + (CHEST - HANG) * (i + 1F) / steps;
            float place = before + 0.42F + 0.07F * this.plan.random(10 + i);
            boolean solid = this.plan.isFoothold(right, place);
            float own = right ? 1F : -1F;

            this.set(ClimbChannel.LOOSE, solid ? 0F : 0.5F).set(ClimbChannel.OUT, 0.39F).set(ClimbChannel.PITCH, 4F).set(ClimbChannel.NOD, -8F).set(ClimbChannel.STRAIN, 0.3F)
                .set(ClimbChannel.ROLL, own * 3F * wobble).set(ClimbChannel.UP, before + 0.03F);

            if (solid)
            {
                this.foot(right, 0.17F, place - 0.14F, 0.34F, 0.75F);
            }
            else
            {
                this.dangle(right, before, 0.3F);
            }

            this.key(3.5F + this.plan.random(20 + i));

            if (solid)
            {
                this.foot(right, 0.16F + 0.05F * this.plan.random(30 + i), place, SOLE, 0.85F);
            }

            this.key(2.5F);

            if (solid && (i == slip || this.plan.isSlick() && this.plan.random(70 + i) < 0.4F))
            {
                this.slip(right, before, place);
            }

            this.set(ClimbChannel.UP, up).set(ClimbChannel.SIDE, own * 0.03F * wobble).set(ClimbChannel.ROLL, own * 6F * wobble).set(ClimbChannel.STRAIN, tired ? 1F : 0.7F).set(ClimbChannel.NOD, 0F);

            if (!this.plan.isFoothold(!right, this.get(ClimbChannel.RIGHT_FOOT_UP.of(!right))) || this.get(ClimbChannel.RIGHT_FOOT_OUT.of(!right)) > 0.2F)
            {
                this.dangle(!right, up, 0.36F);
            }

            this.key(((solid ? 4.5F : 7F) + 1.5F * this.plan.random(40 + i)) * (tired ? 1.3F : 1F));

            right = !right;
        }
    }

    private void slip(boolean right, float before, float place)
    {
        float own = right ? 1F : -1F;

        this.set(ClimbChannel.UP, before + 0.08F).set(ClimbChannel.ROLL, own * 5F);
        this.key(3F);

        this.set(ClimbChannel.UP, before - 0.1F).set(ClimbChannel.ROLL, own * 15F).set(ClimbChannel.SIDE, own * 0.06F).set(ClimbChannel.STRAIN, 1F).set(ClimbChannel.NOD, 22F);
        this.foot(right, 0.16F, place - 0.44F, 0.13F, 0.5F);
        this.key(3F);

        this.foot(right, 0.2F, place - 0.4F, 0.34F, 0.6F);
        this.set(ClimbChannel.UP, before - 0.06F).set(ClimbChannel.ROLL, -own * 4F).set(ClimbChannel.SIDE, 0F);
        this.key(5F);

        this.foot(right, 0.19F, place, SOLE, 0.85F);
        this.set(ClimbChannel.UP, before).set(ClimbChannel.NOD, -6F);
        this.key(5F);
    }

    private void hopOn()
    {
        boolean right = this.plan.rightFirst();
        float own = right ? 1F : -1F;
        float from = this.plan.fromUp();

        this.set(ClimbChannel.UP, Math.min(from + 0.55F, -0.2F)).set(ClimbChannel.OUT, 0.3F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 14F).set(ClimbChannel.ROLL, own * 4F).set(ClimbChannel.NOD, -4F);
        this.hands(0F, PALM, this.plan.grip());
        this.foot(right, STANCE + 0.03F, 0.16F, 0.14F, 0.3F);
        this.foot(!right, STANCE, from + 0.4F, 0.48F, 0F);
        this.key(4F);

        this.set(ClimbChannel.UP, 0.02F).set(ClimbChannel.OUT, 0.04F).set(ClimbChannel.SINK, -0.06F).set(ClimbChannel.PITCH, 18F);
        this.foot(right, STANCE + 0.02F, 0F, -0.18F, 0.2F);
        this.foot(!right, STANCE + 0.02F, 0.1F, 0.32F, 0.1F);
        this.key(4F);

        this.set(ClimbChannel.UP, 0F).set(ClimbChannel.OUT, LANDING * 0.6F).set(ClimbChannel.SINK, -0.16F).set(ClimbChannel.PITCH, 16F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.NOD, 0F);
        this.foot(!right, STANCE, 0.14F, -0.12F, 0.2F);
        this.key(3F);

        this.set(ClimbChannel.OUT, LANDING).set(ClimbChannel.SINK, -0.08F).set(ClimbChannel.PITCH, 8F);
        this.foot(!right, STANCE, 0F, LANDING - 0.06F, 0F);
        this.key(3F);

        this.set(ClimbChannel.SINK, -0.02F).set(ClimbChannel.PITCH, 3F);
        this.foot(right, STANCE, 0.05F, (LANDING - 0.18F) * 0.5F, 0.1F);
        this.key(2F);

        this.foot(right, STANCE, 0F, LANDING, 0F);
        this.key(2.5F);

        if (this.plan.isClumsy())
        {
            this.stagger(right);
        }

        this.set(ClimbChannel.WEIGHT, 0F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 0F);
        this.key(3F);
    }

    private void vault()
    {
        boolean right = this.plan.rightFirst();

        if (this.plan.stop(right) != ClimbPlan.NONE)
        {
            right = !right;
        }

        boolean tucked = this.plan.stop(right) != ClimbPlan.NONE;
        float from = this.plan.fromUp();
        float middle = -this.plan.depth() * 0.5F;

        if (this.plan.isDeep())
        {
            this.vaultDeep(right, tucked, from);
        }
        else if (tucked)
        {
            this.vaultTucked(from, middle);
        }
        else if (this.plan.random(9) < 0.35F)
        {
            this.vaultStriding(right, from, middle);
        }
        else
        {
            this.vaultSideways(right, from, middle);
        }

        this.land(right);
    }

    private void vaultDeep(boolean right, boolean tucked, float from)
    {
        float own = right ? 1F : -1F;
        float swing = tucked ? 0F : 1F;
        float depth = this.plan.depth();
        float half = -depth * 0.5F;
        float grip = this.plan.grip();

        this.set(ClimbChannel.UP, Math.max(from + 0.35F, -0.6F)).set(ClimbChannel.OUT, 0.34F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 28F).set(ClimbChannel.ROLL, -own * 6F * swing).set(ClimbChannel.NOD, 0F);
        this.hand(!right, 1F, PALM, grip);
        this.hand(right, tucked ? 1F : 0.4F, PALM, grip);
        this.foot(right, STANCE + 0.2F * swing, 0.1F, 0.24F, 0.6F);
        this.foot(!right, STANCE, from + 0.4F, 0.5F, 0.1F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.38F).set(ClimbChannel.OUT, 0.06F).set(ClimbChannel.PITCH, 32F).set(ClimbChannel.ROLL, -own * 14F * swing);
        this.foot(right, STANCE + 0.22F * swing, 0.17F, -0.08F, 0.6F);
        this.foot(!right, STANCE, 0.13F, 0.24F, 0.5F);
        this.key(3.5F);

        this.set(ClimbChannel.UP, -0.28F).set(ClimbChannel.OUT, half + 0.04F).set(ClimbChannel.PITCH, tucked ? 36F : 20F).set(ClimbChannel.ROLL, -own * 20F * swing);
        this.hand(right, tucked ? 0.8F : 0F, PALM, grip);
        this.foot(right, STANCE + 0.3F * swing, 0.15F, half - 0.24F, 0.5F);
        this.foot(!right, STANCE - 0.2F * swing, 0.14F, half + 0.12F, 0.4F);
        this.key(4F);

        this.set(ClimbChannel.UP, -0.34F).set(ClimbChannel.OUT, -depth + 0.04F).set(ClimbChannel.PITCH, 14F).set(ClimbChannel.ROLL, -own * 8F * swing);
        this.hands(0F, PALM, grip);
        this.foot(right, STANCE + 0.16F * swing, 0.1F, -depth - 0.2F, 0.3F);
        this.foot(!right, STANCE - 0.08F * swing, 0.13F, -depth + 0.06F, 0.4F);
        this.key(4F);

        this.set(ClimbChannel.UP, -0.5F).set(ClimbChannel.OUT, -depth - 0.28F).set(ClimbChannel.PITCH, 8F).set(ClimbChannel.ROLL, 0F);
        this.foot(right, STANCE + 0.04F, -0.42F, -depth - 0.42F, 0.1F);
        this.foot(!right, STANCE, 0.04F, -depth - 0.2F, 0.3F);
        this.key(3F);
    }

    private void vaultSideways(boolean right, float from, float middle)
    {
        float own = right ? 1F : -1F;

        this.set(ClimbChannel.UP, Math.min(from + 0.3F, -0.4F)).set(ClimbChannel.OUT, 0.36F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 22F).set(ClimbChannel.ROLL, -own * 8F).set(ClimbChannel.NOD, 0F);
        this.hand(!right, 1F, PALM, this.plan.grip());
        this.hand(right, 0.4F, PALM, this.plan.grip());
        this.foot(right, 0.36F, Math.min(from + 0.5F, -0.2F), 0.4F, 0.7F);
        this.foot(!right, STANCE, from + 0.12F, 0.5F, 0.1F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.42F).set(ClimbChannel.OUT, middle + 0.1F).set(ClimbChannel.ROLL, -own * 26F).set(ClimbChannel.SIDE, -own * 0.04F).set(ClimbChannel.PITCH, 16F);
        this.hand(right, 0F, PALM, this.plan.grip());
        this.foot(right, 0.62F, 0.16F, middle - 0.12F, 0.6F);
        this.foot(!right, -0.3F, 0.12F, middle + 0.2F, 0.4F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.5F).set(ClimbChannel.OUT, -this.plan.depth() - 0.3F).set(ClimbChannel.ROLL, -own * 12F).set(ClimbChannel.PITCH, 8F);
        this.hand(!right, 0.6F, PALM, this.plan.grip());
        this.foot(right, 0.34F, -0.36F, -this.plan.depth() - 0.44F, 0.2F);
        this.foot(!right, -0.08F, 0.02F, -this.plan.depth() - 0.2F, 0.3F);
        this.key(4F);
    }

    private void vaultStriding(boolean right, float from, float middle)
    {
        float own = right ? 1F : -1F;

        this.set(ClimbChannel.UP, Math.min(from + 0.3F, -0.4F)).set(ClimbChannel.OUT, 0.36F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 24F).set(ClimbChannel.ROLL, -own * 6F).set(ClimbChannel.NOD, 0F);
        this.hands(1F, PALM, this.plan.grip());
        this.foot(right, 0.42F, -0.1F, 0.26F, 0.9F);
        this.foot(!right, STANCE, from + 0.1F, 0.5F, 0.1F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.44F).set(ClimbChannel.OUT, middle + 0.16F).set(ClimbChannel.ROLL, -own * 14F).set(ClimbChannel.PITCH, 30F);
        this.foot(right, 0.44F, 0.08F, middle - 0.24F, 0.5F);
        this.foot(!right, STANCE + 0.06F, -0.3F, 0.36F, 0.3F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.42F).set(ClimbChannel.OUT, middle - 0.14F).set(ClimbChannel.ROLL, own * 6F);
        this.hands(0.6F, PALM, this.plan.grip());
        this.foot(right, 0.24F, -0.42F, -this.plan.depth() - 0.36F, 0.2F);
        this.foot(!right, 0.34F, 0.14F, middle + 0.12F, 0.8F);
        this.key(4.5F);

        this.set(ClimbChannel.UP, -0.54F).set(ClimbChannel.OUT, -this.plan.depth() - 0.32F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.PITCH, 10F);
        this.hands(0F, PALM, this.plan.grip());
        this.foot(right, STANCE, -0.68F, -this.plan.depth() - 0.36F, 0F);
        this.foot(!right, 0.2F, -0.1F, -this.plan.depth() - 0.2F, 0.4F);
        this.key(4F);
    }

    private void vaultTucked(float from, float middle)
    {
        this.set(ClimbChannel.UP, Math.min(from + 0.35F, -0.36F)).set(ClimbChannel.OUT, 0.38F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 34F).set(ClimbChannel.NOD, 0F);
        this.hands(1F, PALM, this.plan.grip());
        this.foot(true, STANCE, Math.min(from + 0.4F, -0.2F), 0.5F, 0F);
        this.foot(false, STANCE, Math.min(from + 0.34F, -0.26F), 0.54F, 0F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.2F).set(ClimbChannel.OUT, middle + 0.12F).set(ClimbChannel.PITCH, 54F);
        this.foot(true, STANCE, 0.12F, middle + 0.16F, 0.3F);
        this.foot(false, STANCE, 0.1F, middle + 0.2F, 0.3F);
        this.key(5F);

        this.set(ClimbChannel.UP, -0.32F).set(ClimbChannel.OUT, -this.plan.depth() - 0.26F).set(ClimbChannel.PITCH, 22F);
        this.hands(0.2F, PALM, this.plan.grip());
        this.foot(true, STANCE, -0.1F, -this.plan.depth() - 0.4F, 0.1F);
        this.foot(false, STANCE, -0.06F, -this.plan.depth() - 0.36F, 0.1F);
        this.key(4F);
    }

    private void slideOver(boolean right)
    {
        float own = right ? 1F : -1F;
        float depth = this.plan.depth();

        this.set(ClimbChannel.UP, -0.74F).set(ClimbChannel.OUT, 0.32F).set(ClimbChannel.PITCH, 28F).set(ClimbChannel.ROLL, -own * 12F).set(ClimbChannel.LOOSE, 0F).set(ClimbChannel.STRAIN, 0.6F).set(ClimbChannel.SIDE, -own * 0.04F);
        this.foot(right, SWING - 0.06F, -0.24F, 0.24F, 1F);
        this.brace(!right, CHEST - 0.28F);
        this.key(7F);

        this.set(ClimbChannel.UP, -0.62F).set(ClimbChannel.OUT, 0.26F).set(ClimbChannel.ROLL, -own * 18F);
        this.foot(right, SWING - 0.08F, 0.16F, -depth * 0.5F, 1F);
        this.key(4.5F);

        this.set(ClimbChannel.UP, -0.5F).set(ClimbChannel.OUT, 0.12F - depth * 0.5F).set(ClimbChannel.PITCH, 40F).set(ClimbChannel.ROLL, -own * 8F);
        this.foot(right, 0.38F, -0.2F, -depth - 0.2F, 0.6F);
        this.foot(!right, STANCE, -0.8F, 0.18F, 0.2F);
        this.key(6F);

        this.loose = this.time;

        this.set(ClimbChannel.UP, -0.42F).set(ClimbChannel.OUT, -0.08F - depth * 0.5F).set(ClimbChannel.PITCH, 34F).set(ClimbChannel.ROLL, own * 6F).set(ClimbChannel.SIDE, own * 0.03F).set(ClimbChannel.STRAIN, 0.3F);
        this.hands(0.8F, PALM, this.plan.grip());
        this.foot(right, 0.26F, -0.5F, -depth - 0.3F, 0.2F);
        this.foot(!right, 0.28F, 0.1F, 0.12F, 0.8F);
        this.key(6F);

        this.set(ClimbChannel.UP, -0.56F).set(ClimbChannel.OUT, -depth - 0.32F).set(ClimbChannel.PITCH, 12F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.STRAIN, 0F);
        this.hands(0.1F, PALM, this.plan.grip());
        this.foot(right, STANCE, -0.72F, -depth - 0.36F, 0F);
        this.foot(!right, 0.18F, -0.12F, -depth - 0.2F, 0.4F);
        this.key(5F);

        this.land(right);
    }

    private void land(boolean right)
    {
        float out = -this.plan.depth() + LANDING - 0.02F;
        float floor = this.plan.isFalling() ? -ClimbPlan.FREE_FALL : Math.min(this.plan.landing(), -0.3F);
        float drop = Math.max(this.get(ClimbChannel.UP) - floor, 0F);
        float bend = Math.min(0.1F + drop * 0.12F, 0.36F);

        this.set(ClimbChannel.UP, floor).set(ClimbChannel.OUT, out).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.PITCH, 10F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.STRAIN, 0F).set(ClimbChannel.LOOSE, 0F);
        this.hands(0F, PALM, this.plan.grip());
        this.foot(right, STANCE, floor, out - 0.03F, 0F);
        this.foot(!right, STANCE, floor, out + 0.08F, 0F);
        this.key(2F + 5F * (float) Math.sqrt(drop));

        if (this.plan.isFalling())
        {
            return;
        }

        this.set(ClimbChannel.SINK, -bend).set(ClimbChannel.PITCH, 12F + bend * 50F).set(ClimbChannel.NOD, 6F);
        this.key(3F);

        if (this.plan.isClumsy())
        {
            float own = right ? 1F : -1F;

            this.set(ClimbChannel.SINK, -bend * 0.7F - 0.05F).set(ClimbChannel.PITCH, 30F).set(ClimbChannel.ROLL, own * 11F).set(ClimbChannel.SIDE, own * 0.06F).set(ClimbChannel.NOD, 12F);
            this.key(5F);
            this.set(ClimbChannel.ROLL, -own * 5F).set(ClimbChannel.PITCH, 16F).set(ClimbChannel.SIDE, -own * 0.02F);
            this.key(5F);
            this.set(ClimbChannel.ROLL, 0F).set(ClimbChannel.SIDE, 0F);
        }

        this.set(ClimbChannel.SINK, -0.02F).set(ClimbChannel.PITCH, 3F).set(ClimbChannel.NOD, 0F);
        this.key(5F + bend * 8F);

        this.set(ClimbChannel.WEIGHT, 0F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 0F);
        this.key(4F);
    }

    private void crawlIn()
    {
        boolean right = this.plan.rightFirst();

        this.set(ClimbChannel.UP, -0.98F).set(ClimbChannel.OUT, 0.42F).set(ClimbChannel.PITCH, 44F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.LOOSE, 0F).set(ClimbChannel.STRAIN, 0.5F).set(ClimbChannel.NOD, -10F);
        this.brace(right, CHEST - 0.1F);
        this.brace(!right, CHEST - 0.32F);
        this.key(7F);

        this.set(ClimbChannel.UP, -0.74F).set(ClimbChannel.OUT, 0.3F).set(ClimbChannel.PITCH, 68F).set(ClimbChannel.STRAIN, 1F).set(ClimbChannel.NOD, -24F);
        this.hand(right, 1F, PALM, -0.36F);
        this.foot(right, STANCE + 0.03F, -0.95F, 0.12F, 0.5F);
        this.foot(!right, STANCE, -1.1F, 0.4F, 0F);
        this.key(8F);

        this.set(ClimbChannel.UP, -0.56F).set(ClimbChannel.OUT, 0.1F).set(ClimbChannel.PITCH, 80F).set(ClimbChannel.ROLL, 5F);
        this.hand(!right, 1F, PALM, -0.56F);
        this.foot(right, STANCE, -0.55F, 0.66F, 0F);
        this.foot(!right, STANCE + 0.02F, -0.5F, 0.4F, 0.3F);
        this.key(8F);

        this.set(ClimbChannel.UP, -0.3F).set(ClimbChannel.OUT, -0.16F).set(ClimbChannel.SINK, -0.25F).set(ClimbChannel.PITCH, 84F).set(ClimbChannel.ROLL, -5F).set(ClimbChannel.STRAIN, 0.6F);
        this.hand(right, 1F, PALM, -0.84F);
        this.foot(right, STANCE, -0.24F, 0.34F, 0.3F);
        this.foot(!right, STANCE, -0.1F, 0.52F, 0F);
        this.key(8F);

        this.set(ClimbChannel.UP, 0F).set(ClimbChannel.OUT, LANDING).set(ClimbChannel.SINK, -0.54F).set(ClimbChannel.PITCH, 87F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.STRAIN, 0F);
        this.hands(1F, PALM, -0.98F);
        this.foot(right, STANCE, 0.1F, 0.32F, 0F);
        this.foot(!right, STANCE, 0.1F, 0.3F, 0F);
        this.key(8F);
    }

    private void climbOver()
    {
        boolean right = this.plan.rightFirst();

        if (this.plan.stop(right) != ClimbPlan.NONE)
        {
            this.bump(right);
            right = !right;

            if (this.plan.stop(right) != ClimbPlan.NONE)
            {
                if (this.plan.random(5) < 0.6F)
                {
                    this.bump(right);
                }

                if (this.plan.isOver())
                {
                    this.vaultTucked(CHEST, -this.plan.depth() * 0.5F);
                    this.land(right);
                }
                else
                {
                    this.pullUp(this.plan.random(6) < 0.5F);
                }

                return;
            }
        }

        if (this.plan.isOver())
        {
            this.slideOver(right);
        }
        else
        {
            this.swingLeg(right);
        }
    }

    private void bump(boolean right)
    {
        float own = right ? 1F : -1F;
        float stop = this.plan.stop(right);
        boolean top = stop == ClimbPlan.ON_TOP;
        float side = top ? 0.44F : Math.max(stop - FOOT, 0.14F);

        this.set(ClimbChannel.UP, CHEST + 0.08F).set(ClimbChannel.PITCH, 12F).set(ClimbChannel.ROLL, -own * 8F).set(ClimbChannel.LOOSE, 0F).set(ClimbChannel.STRAIN, 0.5F).set(ClimbChannel.OUT, 0.4F);
        this.foot(right, side * 0.8F, top ? -0.15F : -0.6F, 0.3F, 1F);
        this.brace(!right, CHEST - 0.28F);
        this.key(6F);

        this.set(ClimbChannel.ROLL, -own * 11F);
        this.foot(right, side, top ? 0.14F : -0.42F, top ? 0.13F : 0.24F, 1F);
        this.key(2.5F);

        this.set(ClimbChannel.SIDE, -own * 0.05F).set(ClimbChannel.ROLL, -own * 6F).set(ClimbChannel.STRAIN, 1F);
        this.foot(right, side - (top ? 0.02F : 0.13F), top ? 0.06F : -0.5F, top ? 0.32F : 0.28F, 1F);
        this.key(2.5F);

        this.set(ClimbChannel.GLANCE, own * 28F).set(ClimbChannel.NOD, 12F);
        this.key(5F);

        this.set(ClimbChannel.UP, CHEST).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.STRAIN, 0.3F).set(ClimbChannel.GLANCE, 0F).set(ClimbChannel.NOD, 0F);
        this.brace(right, CHEST - 0.3F);
        this.key(6F);
    }

    private void swingLeg(boolean right)
    {
        float own = right ? 1F : -1F;
        float edge = this.plan.edge(right);
        float plant = Math.max(Math.min(PLANT, edge - 0.08F), 0.14F);

        this.set(ClimbChannel.UP, -0.76F).set(ClimbChannel.OUT, 0.32F).set(ClimbChannel.PITCH, 26F).set(ClimbChannel.ROLL, -own * 12F).set(ClimbChannel.LOOSE, 0F).set(ClimbChannel.STRAIN, 0.6F).set(ClimbChannel.SIDE, -own * 0.04F);
        this.foot(right, SWING - 0.06F, -0.26F, 0.24F, 1F);
        this.brace(!right, CHEST - 0.28F);
        this.key(7F);

        this.set(ClimbChannel.UP, -0.67F).set(ClimbChannel.ROLL, -own * 16F);
        this.foot(right, Math.max(plant, SWING - 0.08F), 0.15F, 0.02F, 1F);
        this.key(4.5F);

        this.set(ClimbChannel.UP, -0.62F).set(ClimbChannel.PITCH, 32F);
        this.foot(right, plant, 0F, -0.15F, 1F);
        this.key(3.5F);

        this.set(ClimbChannel.UP, -0.42F).set(ClimbChannel.OUT, 0.1F).set(ClimbChannel.PITCH, 40F).set(ClimbChannel.ROLL, -own * 7F).set(ClimbChannel.SIDE, own * 0.05F).set(ClimbChannel.STRAIN, 0.8F);
        this.hand(!right, 0.9F, PALM, -0.2F);
        this.foot(!right, STANCE, -0.85F, 0.16F, 0.2F);
        this.key(7F);

        this.set(ClimbChannel.UP, -0.24F).set(ClimbChannel.OUT, -0.1F).set(ClimbChannel.PITCH, 40F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.STRAIN, 0.3F);
        this.hands(0.5F, PALM, -0.36F);
        this.foot(!right, STANCE + 0.03F, -0.02F, 0.17F, 0.5F);
        this.key(5.5F);

        this.standUp(right);
    }

    private void pullUp(boolean right)
    {
        this.set(ClimbChannel.UP, -0.66F).set(ClimbChannel.OUT, 0.32F).set(ClimbChannel.PITCH, 24F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.LOOSE, 0F).set(ClimbChannel.STRAIN, 1F);
        this.brace(right, CHEST - 0.05F);
        this.brace(!right, CHEST - 0.3F);
        this.key(11F);

        this.set(ClimbChannel.UP, -0.52F).set(ClimbChannel.OUT, 0.26F).set(ClimbChannel.PITCH, 36F);
        this.foot(right, STANCE, -0.4F, 0.24F, 0.6F);
        this.foot(!right, STANCE, -1.05F, 0.14F, 0.3F);
        this.key(8F);

        this.set(ClimbChannel.UP, -0.44F).set(ClimbChannel.OUT, 0.22F).set(ClimbChannel.PITCH, 42F);
        this.foot(right, STANCE + 0.02F, 0.08F, 0.13F, 0.7F);
        this.key(5F);

        this.hands(1F, PALM, -0.2F);
        this.foot(right, STANCE + 0.02F, 0F, -0.12F, 0.6F);
        this.set(ClimbChannel.UP, -0.4F).set(ClimbChannel.OUT, 0.14F);
        this.key(4F);

        this.set(ClimbChannel.UP, -0.22F).set(ClimbChannel.OUT, -0.1F).set(ClimbChannel.PITCH, 42F).set(ClimbChannel.STRAIN, 0.5F);
        this.hands(0.5F, PALM, -0.36F);
        this.foot(!right, STANCE, -0.05F, 0.17F, 0.4F);
        this.key(7F);

        this.standUp(right);
    }

    private void stayLow(boolean right)
    {
        this.set(ClimbChannel.UP, -0.1F).set(ClimbChannel.OUT, -0.22F).set(ClimbChannel.SINK, -0.26F).set(ClimbChannel.PITCH, 50F).set(ClimbChannel.STRAIN, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.NOD, 8F);
        this.hands(0.6F, PALM, -0.5F);
        this.foot(!right, STANCE, 0.1F, -0.1F, 0.3F);
        this.key(4F);

        this.set(ClimbChannel.UP, 0F).set(ClimbChannel.OUT, LANDING).set(ClimbChannel.SINK, -0.38F).set(ClimbChannel.PITCH, 44F);
        this.hands(0.2F, PALM, -0.6F);
        this.foot(!right, STANCE, 0F, LANDING - 0.03F, 0.1F);
        this.key(4F);

        this.set(ClimbChannel.SINK, -0.36F).set(ClimbChannel.PITCH, 38F);
        this.hands(0F, PALM, -0.6F);
        this.foot(right, (this.get(ClimbChannel.RIGHT_FOOT_SIDE.of(right)) * (right ? 1F : -1F) + STANCE) * 0.5F, 0.07F, (LANDING - 0.15F) * 0.5F, 0.2F);
        this.key(3F);

        this.set(ClimbChannel.SINK, -0.34F).set(ClimbChannel.PITCH, 34F).set(ClimbChannel.NOD, 4F);
        this.foot(right, STANCE, 0F, LANDING, 0F);
        this.key(4F);
    }

    private void standUp(boolean right)
    {
        if (this.plan.room() == ClimbPlan.CROUCHING)
        {
            this.stayLow(right);

            return;
        }

        this.set(ClimbChannel.UP, -0.06F).set(ClimbChannel.OUT, -0.24F).set(ClimbChannel.SINK, -0.14F).set(ClimbChannel.PITCH, 36F).set(ClimbChannel.STRAIN, 0F).set(ClimbChannel.SIDE, 0F).set(ClimbChannel.ROLL, 0F);
        this.hands(0.2F, PALM, -0.45F);
        this.foot(!right, STANCE, 0.1F, -0.1F, 0.3F);
        this.key(4F);

        this.set(ClimbChannel.UP, 0F).set(ClimbChannel.OUT, LANDING).set(ClimbChannel.SINK, -0.2F).set(ClimbChannel.PITCH, 26F).set(ClimbChannel.NOD, -8F);
        this.hands(0F, PALM, -0.45F);
        this.foot(!right, STANCE, 0F, LANDING - 0.03F, 0.1F);
        this.key(4F);

        this.set(ClimbChannel.SINK, -0.1F).set(ClimbChannel.PITCH, 14F);
        this.foot(right, (this.get(ClimbChannel.RIGHT_FOOT_SIDE.of(right)) * (right ? 1F : -1F) + STANCE) * 0.5F, 0.07F, (LANDING - 0.15F) * 0.5F, 0.2F);
        this.key(3F);

        this.set(ClimbChannel.SINK, -0.03F).set(ClimbChannel.PITCH, 4F).set(ClimbChannel.NOD, 0F);
        this.foot(right, STANCE, 0F, LANDING, 0F);
        this.key(3F);

        if (this.plan.kind() == ClimbPlan.TALL || this.plan.isClumsy())
        {
            this.stagger(right);
        }

        this.set(ClimbChannel.WEIGHT, 0F).set(ClimbChannel.SINK, 0F).set(ClimbChannel.PITCH, 0F);
        this.key(4F);
    }

    private void stagger(boolean right)
    {
        float own = right ? 1F : -1F;

        this.set(ClimbChannel.SIDE, own * 0.07F).set(ClimbChannel.ROLL, own * 13F).set(ClimbChannel.PITCH, 14F).set(ClimbChannel.NOD, 10F).set(ClimbChannel.SINK, -0.08F);
        this.foot(right, STANCE + 0.05F, 0.08F, LANDING - 0.06F, 0.1F);
        this.key(4F);

        this.foot(right, STANCE + 0.13F, 0F, LANDING - 0.1F, 0.1F);
        this.set(ClimbChannel.ROLL, own * 9F).set(ClimbChannel.SINK, -0.12F);
        this.key(3F);

        this.set(ClimbChannel.SIDE, -own * 0.03F).set(ClimbChannel.ROLL, -own * 7F).set(ClimbChannel.PITCH, 20F).set(ClimbChannel.SINK, -0.06F);
        this.foot(right, STANCE + 0.05F, 0.05F, LANDING - 0.04F, 0.1F);
        this.key(5F);

        this.set(ClimbChannel.SIDE, 0F).set(ClimbChannel.ROLL, 0F).set(ClimbChannel.PITCH, 12F).set(ClimbChannel.SINK, -0.04F).set(ClimbChannel.NOD, 4F);
        this.foot(right, STANCE, 0F, LANDING, 0F);
        this.key(6F);

        this.set(ClimbChannel.PITCH, 4F).set(ClimbChannel.NOD, 0F).set(ClimbChannel.SINK, -0.02F);
        this.key(8F);
    }

    private void brace(boolean right, float up)
    {
        if (this.plan.isFoothold(right, up))
        {
            this.foot(right, STANCE + 0.03F, up, SOLE, 0.5F);
        }
        else
        {
            this.dangle(right, this.get(ClimbChannel.UP), 0.36F);
        }
    }

    private void dangle(boolean right, float up, float out)
    {
        this.foot(right, STANCE, up + 0.05F, out, 0.1F);
    }

    private void hands(float weight, float up, float out)
    {
        this.hand(true, weight, up, out);
        this.hand(false, weight, up, out);
    }

    private void hand(boolean right, float weight, float up, float out)
    {
        float side = this.plan.hand(right);

        this.set(ClimbChannel.RIGHT_HAND.of(right), side == ClimbPlan.NONE ? 0F : weight)
            .set(ClimbChannel.RIGHT_HAND_SIDE.of(right), right ? side : -side)
            .set(ClimbChannel.RIGHT_HAND_UP.of(right), up)
            .set(ClimbChannel.RIGHT_HAND_OUT.of(right), out);
    }

    private void feet(float side, float up, float out, float knee)
    {
        this.foot(true, side, up, out, knee);
        this.foot(false, side, up, out, knee);
    }

    private void foot(boolean right, float side, float up, float out, float knee)
    {
        this.set(ClimbChannel.RIGHT_FOOT_SIDE.of(right), right ? side : -side)
            .set(ClimbChannel.RIGHT_FOOT_UP.of(right), up)
            .set(ClimbChannel.RIGHT_FOOT_OUT.of(right), out)
            .set(ClimbChannel.RIGHT_KNEE.of(right), knee);
    }

    private float get(ClimbChannel channel)
    {
        return this.now[channel.ordinal()];
    }

    private ClimbTimeline set(ClimbChannel channel, float value)
    {
        this.now[channel.ordinal()] = value;

        return this;
    }

    private void key(float ticks)
    {
        this.time += ticks;
        this.keys.add(new Key(this.time, this.now.clone()));
    }

    private float[][] slopes()
    {
        int size = this.keys.size();
        float[][] slopes = new float[size][ClimbChannel.COUNT];

        for (int i = 1; i < size - 1; i++)
        {
            Key a = this.keys.get(i - 1);
            Key b = this.keys.get(i);
            Key c = this.keys.get(i + 1);
            float before = b.time - a.time;
            float after = c.time - b.time;

            for (int j = 0; j < ClimbChannel.COUNT; j++)
            {
                float first = (b.values[j] - a.values[j]) / before;
                float second = (c.values[j] - b.values[j]) / after;

                if (first * second > 0F)
                {
                    float w1 = 2F * after + before;
                    float w2 = after + 2F * before;

                    slopes[i][j] = (w1 + w2) / (w1 / first + w2 / second);
                }
            }
        }

        return slopes;
    }

    float[] sample(float ticks)
    {
        int next = 1;

        while (next < this.keys.size() - 1 && this.keys.get(next).time < ticks)
        {
            next += 1;
        }

        Key a = this.keys.get(next - 1);
        Key b = this.keys.get(next);
        float length = b.time - a.time;
        float x = Math.max(0F, Math.min(1F, (ticks - a.time) / length));
        float x2 = x * x;
        float x3 = x2 * x;
        float[] values = new float[ClimbChannel.COUNT];

        for (int i = 0; i < values.length; i++)
        {
            values[i] = (2F * x3 - 3F * x2 + 1F) * a.values[i] + (x3 - 2F * x2 + x) * length * this.slopes[next - 1][i]
                + (3F * x2 - 2F * x3) * b.values[i] + (x3 - x2) * length * this.slopes[next][i];
        }

        return values;
    }

    private record Key(float time, float[] values)
    {}
}
