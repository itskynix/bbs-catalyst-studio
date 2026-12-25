package mchorse.bbs_mod.climb;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import org.joml.Vector3f;

import java.util.List;

public class Climb
{
    public static final String ID = "climb";
    public static final String PROGRESS = "climb_progress";
    public static final String TIRED = "climb_tired";
    public static final float RELEASE_TICKS = 6F;

    private static final float HIPS = 0.703125F;
    private static final float EYES = 1.62F - HIPS;

    public boolean live;
    public String recorded = "";
    public double recordedProgress;
    public double recordedTired;

    private State previous = State.NONE;
    private State state = State.NONE;
    private float time;

    public static boolean is(String id)
    {
        return ID.equals(id) || PROGRESS.equals(id) || TIRED.equals(id);
    }

    public static float fade(float ticks)
    {
        float x = MathUtils.clamp(ticks / RELEASE_TICKS, 0F, 1F);

        return 1F - x * x * (3F - 2F * x);
    }

    public static State sample(KeyframeChannel<String> channel, KeyframeChannel<Double> progress, KeyframeChannel<Double> tired, float tick)
    {
        List<Keyframe<String>> keyframes = channel.getKeyframes();
        int index = -1;

        while (index + 1 < keyframes.size() && keyframes.get(index + 1).getTick() <= tick)
        {
            index += 1;
        }

        if (index < 0)
        {
            return State.NONE;
        }

        ClimbPlan plan = ClimbPlan.parse(keyframes.get(index).getValue());

        if (plan != null)
        {
            return new State(plan, progress(channel, progress, tick), 1F, true, tired.interpolate(tick, 0D).floatValue());
        }

        while (index > 0 && ClimbPlan.parse(keyframes.get(index - 1).getValue()) == null)
        {
            index -= 1;
        }

        float released = keyframes.get(index).getTick();

        if (index == 0 || tick - released >= RELEASE_TICKS)
        {
            return State.NONE;
        }

        return new State(ClimbPlan.parse(keyframes.get(index - 1).getValue()), progress.interpolate(released, 0D).floatValue(), fade(tick - released), false, tired.interpolate(released, 0D).floatValue());
    }

    public static float progress(KeyframeChannel<String> channel, KeyframeChannel<Double> progress, float tick)
    {
        ClimbPlan plan = ClimbPlan.parse(channel.interpolate(tick, ""));

        for (Keyframe<String> keyframe : channel.getKeyframes())
        {
            if (keyframe.getTick() <= tick)
            {
                continue;
            }

            ClimbPlan next = ClimbPlan.parse(keyframe.getValue());

            if (plan != null && next != null && !plan.isSame(next))
            {
                tick = Math.min(tick, keyframe.getTick() - 1F);
            }

            break;
        }

        return progress.interpolate(tick, 0D).floatValue();
    }

    public void set(State state, float time)
    {
        this.previous = state;
        this.state = state;
        this.time = time;
    }

    public void advance(State state, float time)
    {
        this.previous = this.state;
        this.state = state;
        this.time = time;
    }

    public ClimbPlan getPlan()
    {
        return this.state.plan == null ? this.previous.plan : this.state.plan;
    }

    public float getWeight(float transition)
    {
        return Lerps.lerp(this.previous.weight, this.state.weight, transition);
    }

    public ClimbFrame getFrame(float transition)
    {
        ClimbPlan plan = this.getPlan();

        if (plan == null)
        {
            return null;
        }

        float to = this.state.plan == null ? this.previous.progress : this.state.progress;
        float from = this.previous.plan == null || !plan.isSame(this.previous.plan) ? to : this.previous.progress;

        return plan.frame(Lerps.lerp(from, to, transition)).tire(this.state.tired, this.getTime(transition));
    }

    public boolean isCarried()
    {
        return this.state.carried;
    }

    public Vector3f getEyes(float transition, float bodyYaw, float standing)
    {
        float weight = this.getWeight(transition);
        ClimbFrame frame = weight > 0F ? this.getFrame(transition) : null;

        if (frame == null)
        {
            return null;
        }

        float time = this.getTime(transition);

        float pose = frame.get(ClimbChannel.WEIGHT);
        Vector3f eyes = new Vector3f(0F, EYES, 0F)
            .rotateZ(-MathUtils.toRad(frame.roll(time) * pose))
            .rotateX(-MathUtils.toRad(frame.pitch(time) * pose))
            .add(0F, HIPS + frame.get(ClimbChannel.SINK) * pose, 0F)
            .rotateY(MathUtils.PI - MathUtils.toRad(bodyYaw));

        return this.state.carried ? eyes : new Vector3f(0F, standing, 0F).lerp(eyes, weight);
    }

    public float getTime(float transition)
    {
        return this.time + transition;
    }

    public record State(ClimbPlan plan, float progress, float weight, boolean carried, float tired)
    {
        public static final State NONE = new State(null, 0F, 0F, false, 0F);
    }
}
