package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.List;

public class HandHold
{
    public static final String ID = "holding";
    public static final float REACH_TICKS = 5F;
    public static final float RELEASE_TICKS = 7F;

    private static final float REACH_FADE = 0.8F;

    public boolean live;
    public String recorded = "";

    private IEntity target;
    private float weight;
    private float previous;

    public static float ease(float value)
    {
        float x = MathUtils.clamp(value, 0F, 1F);

        return x * x * (3F - 2F * x);
    }

    public static float reach(float beyond)
    {
        return 1F - ease(beyond / REACH_FADE);
    }

    public static Grip sample(KeyframeChannel<String> channel, float tick)
    {
        List<Keyframe<String>> keyframes = channel.getKeyframes();
        int index = -1;

        for (int i = 0; i < keyframes.size() && keyframes.get(i).getTick() <= tick; i++)
        {
            index = i;
        }

        String current = index < 0 ? "" : keyframes.get(index).getValue();

        if (!current.isEmpty())
        {
            return new Grip(current, 1F);
        }

        Grip grip = Grip.NONE;

        if (index > 0 && !keyframes.get(index - 1).getValue().isEmpty())
        {
            grip = new Grip(keyframes.get(index - 1).getValue(), 1F - ease((tick - keyframes.get(index).getTick()) / RELEASE_TICKS));
        }

        if (index + 1 < keyframes.size() && !keyframes.get(index + 1).getValue().isEmpty())
        {
            Grip next = new Grip(keyframes.get(index + 1).getValue(), 1F - ease((keyframes.get(index + 1).getTick() - tick) / REACH_TICKS));

            if (next.weight > grip.weight)
            {
                grip = next;
            }
        }

        return grip.weight <= 0F ? Grip.NONE : grip;
    }

    public void set(IEntity target, float previous, float weight)
    {
        this.target = target;
        this.previous = previous;
        this.weight = weight;
    }

    public void clear()
    {
        this.set(null, 0F, 0F);
    }

    public IEntity getTarget()
    {
        return this.target;
    }

    public float getWeight(float transition)
    {
        return this.target == null ? 0F : Lerps.lerp(this.previous, this.weight, transition);
    }

    public record Grip(String id, float weight)
    {
        public static final Grip NONE = new Grip("", 0F);
    }
}
