package mchorse.bbs_mod.climb;

import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Vector3d;

import java.util.Locale;

public class ClimbFrame
{
    private static final ClimbChannel[] POINTS = {ClimbChannel.SIDE, ClimbChannel.RIGHT_HAND_SIDE, ClimbChannel.LEFT_HAND_SIDE, ClimbChannel.RIGHT_FOOT_SIDE, ClimbChannel.LEFT_FOOT_SIDE};
    private static final float SWAP = 150F;
    private static final float TIRED = 0.35F;

    private final ClimbPlan plan;
    private final float[] values;

    ClimbFrame(ClimbPlan plan, float[] values)
    {
        this.plan = plan;
        this.values = values;
    }

    public ClimbFrame tire(float tired, float time)
    {
        if (tired <= 0F)
        {
            return this;
        }

        float rest = this.get(ClimbChannel.REST);
        ClimbFrame frame = new ClimbFrame(this.plan, this.values.clone());

        frame.add(ClimbChannel.STRAIN, tired * (0.5F + 1.5F * rest));

        if (tired > TIRED && rest > 0F && this.plan.hand(true) != ClimbPlan.NONE && this.plan.hand(false) != ClimbPlan.NONE)
        {
            float phase = time - (float) Math.floor(time / SWAP) * SWAP;
            float share = rest * HandHold.ease((tired - TIRED) / 0.2F);

            frame.shake(true, share * bump(phase - 10F), time);
            frame.shake(false, share * bump(phase - 85F), time);
        }

        return frame;
    }

    private void shake(boolean right, float share, float time)
    {
        float own = right ? 1F : -1F;

        this.blend(ClimbChannel.RIGHT_HAND_SIDE.of(right), this.get(ClimbChannel.SIDE) + own * (0.4F + 0.03F * wave(time, 4.1F, 0F)), share);
        this.blend(ClimbChannel.RIGHT_HAND_UP.of(right), this.get(ClimbChannel.UP) + 0.78F + 0.03F * wave(time, 3.3F, 1F), share);
        this.blend(ClimbChannel.RIGHT_HAND_OUT.of(right), this.get(ClimbChannel.OUT) + 0.12F, share);
        this.add(ClimbChannel.ROLL, own * 9F * share);
        this.add(ClimbChannel.GLANCE, own * 22F * share);
    }

    private void add(ClimbChannel channel, float value)
    {
        this.values[channel.ordinal()] += value;
    }

    private void blend(ClimbChannel channel, float value, float share)
    {
        this.add(channel, (value - this.get(channel)) * share);
    }

    private static float bump(float time)
    {
        return HandHold.ease(time / 9F) * (1F - HandHold.ease((time - 38F) / 10F));
    }

    public String write(ClimbPlan next)
    {
        double angle = Math.toRadians(next.fromTurn());
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);
        double side = next.fromSide() + ClimbPlan.HANG_OUT * sin;
        double out = next.fromOut() - ClimbPlan.HANG_OUT * cos;
        double up = this.plan.y() - next.y();
        float[] values = this.values.clone();

        for (ClimbChannel channel : POINTS)
        {
            int i = channel.ordinal();
            int j = channel == ClimbChannel.SIDE ? ClimbChannel.OUT.ordinal() : i + 2;
            float a = this.values[i];
            float b = this.values[j];

            values[i] = (float) (side + a * cos - b * sin);
            values[j] = (float) (out + a * sin + b * cos);
            values[channel == ClimbChannel.SIDE ? ClimbChannel.UP.ordinal() : i + 1] += (float) up;
        }

        values[ClimbChannel.TURN.ordinal()] = 1F;

        StringBuilder builder = new StringBuilder();

        for (float value : values)
        {
            builder.append(builder.isEmpty() ? "" : ",").append(String.format(Locale.ROOT, "%.3f", value));
        }

        return builder.toString();
    }

    public float get(ClimbChannel channel)
    {
        return this.values[channel.ordinal()];
    }

    public Vector3d position()
    {
        return this.plan.world(this.get(ClimbChannel.SIDE), this.get(ClimbChannel.UP), this.get(ClimbChannel.OUT));
    }

    public float yaw()
    {
        return this.plan.yaw() + this.plan.fromTurn() * this.get(ClimbChannel.TURN);
    }

    public Vector3d hand(boolean right)
    {
        return this.plan.world(
            this.get(ClimbChannel.RIGHT_HAND_SIDE.of(right)),
            this.get(ClimbChannel.RIGHT_HAND_UP.of(right)),
            this.get(ClimbChannel.RIGHT_HAND_OUT.of(right))
        );
    }

    public Vector3d foot(boolean right, float time)
    {
        float loose = this.get(ClimbChannel.LOOSE);
        float phase = right ? 0F : 1.9F;
        float across = 0.025F * loose * wave(time, 47F, phase);
        float along = 0.055F * loose * wave(time, 39F, phase * 0.6F);
        double angle = Math.toRadians(this.plan.fromTurn() * this.get(ClimbChannel.TURN));
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);

        return this.plan.world(
            this.get(ClimbChannel.RIGHT_FOOT_SIDE.of(right)) + across * cos - along * sin,
            this.get(ClimbChannel.RIGHT_FOOT_UP.of(right)),
            this.get(ClimbChannel.RIGHT_FOOT_OUT.of(right)) + across * sin + along * cos
        );
    }

    public float roll(float time)
    {
        return this.get(ClimbChannel.ROLL) + 2.2F * this.get(ClimbChannel.LOOSE) * wave(time, 43F, 0.7F) + 0.9F * this.get(ClimbChannel.STRAIN) * wave(time, 3.1F, 0F);
    }

    public float pitch(float time)
    {
        return this.get(ClimbChannel.PITCH) + 1.4F * this.get(ClimbChannel.LOOSE) * wave(time, 39F, 0F) + 0.8F * this.get(ClimbChannel.STRAIN) * wave(time, 4.3F, 1.1F);
    }

    private static float wave(float time, float period, float phase)
    {
        return (float) Math.sin(time * MathUtils.PI * 2F / period + phase);
    }
}
