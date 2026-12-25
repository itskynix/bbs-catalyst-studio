package mchorse.bbs_mod.forms.entities;

import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.util.math.BlockPos;
import org.joml.Vector2f;

import java.util.List;

public class HandHold
{
    public static final String ID = "holding";
    public static final float REACH_TICKS = 5F;
    public static final float RELEASE_TICKS = 7F;

    private static final float REACH_FADE = 0.8F;
    public static final double PUSH_SPEED = 0.045D;

    private static final float BRACED = 0.35F;
    private static final String INSIDE = "*";
    private static final String PUSH = "^";
    private static final String BLOCK = "@";
    private static final String HANDS = ",";

    public final Grasp right = new Grasp();
    public final Grasp left = new Grasp();

    public boolean live;
    public String recorded = "";

    private final Vector2f stir = new Vector2f();
    private final Vector2f previousStir = new Vector2f();
    private float time;
    private float previousTime;
    private float strain;
    private float previousStrain;

    public static float ease(float value)
    {
        float x = MathUtils.clamp(value, 0F, 1F);

        return x * x * (3F - 2F * x);
    }

    public static float reach(float beyond)
    {
        return 1F - ease(beyond / REACH_FADE);
    }

    public static String part(String value, boolean right)
    {
        int comma = value.indexOf(HANDS);

        if (comma < 0)
        {
            return right ? value : "";
        }

        return right ? value.substring(0, comma) : value.substring(comma + 1);
    }

    public static String join(String right, String left)
    {
        return left.isEmpty() ? right : right + HANDS + left;
    }

    public static String inside(String target)
    {
        return target.isEmpty() || target.endsWith(INSIDE) ? target : target + INSIDE;
    }

    public static String push(String target)
    {
        return target.isEmpty() || target.endsWith(PUSH) ? target : target + PUSH;
    }

    public static String outside(String target)
    {
        return target.endsWith(INSIDE) || target.endsWith(PUSH) ? target.substring(0, target.length() - 1) : target;
    }

    public static float strain(float pace)
    {
        float share = MathUtils.clamp(pace, -1F, 1F);

        return share >= 0F ? BRACED + (1F - BRACED) * share : BRACED + (1F + BRACED) * share;
    }

    public static String block(BlockPos pos)
    {
        return BLOCK + pos.getX() + " " + pos.getY() + " " + pos.getZ();
    }

    public static Grip sample(KeyframeChannel<String> channel, float tick)
    {
        return sample(channel, tick, true);
    }

    public static Grip sample(KeyframeChannel<String> channel, float tick, boolean right)
    {
        List<Keyframe<String>> keyframes = channel.getKeyframes();
        int next = 0;

        while (next < keyframes.size() && keyframes.get(next).getTick() <= tick)
        {
            next += 1;
        }

        int index = next - 1;
        String current = index < 0 ? "" : part(keyframes.get(index).getValue(), right);

        if (!current.isEmpty())
        {
            return new Grip(current, 1F);
        }

        Grip grip = Grip.NONE;

        while (index > 0 && part(keyframes.get(index - 1).getValue(), right).isEmpty())
        {
            index -= 1;
        }

        if (index > 0)
        {
            grip = new Grip(part(keyframes.get(index - 1).getValue(), right), 1F - ease((tick - keyframes.get(index).getTick()) / RELEASE_TICKS));
        }

        while (next < keyframes.size() && part(keyframes.get(next).getValue(), right).isEmpty())
        {
            next += 1;
        }

        if (next < keyframes.size())
        {
            Grip coming = new Grip(part(keyframes.get(next).getValue(), right), 1F - ease((keyframes.get(next).getTick() - tick) / REACH_TICKS));

            if (coming.weight > grip.weight)
            {
                grip = coming;
            }
        }

        return grip.weight <= 0F ? Grip.NONE : grip;
    }

    public Grasp hand(boolean right)
    {
        return right ? this.right : this.left;
    }

    public void clear()
    {
        this.right.clear();
        this.left.clear();
    }

    public void setMotion(float previousTime, float time, float x, float y)
    {
        this.previousStir.set(this.stir);
        this.stir.set(x, y);
        this.previousTime = previousTime;
        this.time = time;
    }

    public void setMotion(float time, float x, float y)
    {
        this.setMotion(time, time, x, y);
        this.previousStir.set(this.stir);
    }

    public void setStrain(float strain)
    {
        this.setStrain(strain, strain);
    }

    public void setStrain(float previous, float strain)
    {
        this.previousStrain = previous;
        this.strain = strain;
    }

    public float getStrain(float transition)
    {
        return Lerps.lerp(this.previousStrain, this.strain, transition);
    }

    public boolean isPush()
    {
        return this.right.isPush() || this.left.isPush();
    }

    public IEntity getPushed()
    {
        return this.right.isPush() ? this.right.target : this.left.isPush() ? this.left.target : null;
    }

    public float getTime(float transition)
    {
        return Lerps.lerp(this.previousTime, this.time, transition);
    }

    public Vector2f getStir(float transition)
    {
        return new Vector2f(this.previousStir).lerp(this.stir, transition);
    }

    public static class Grasp
    {
        private IEntity target;
        private Grip grip = Grip.NONE;
        private float previous;

        public void set(IEntity target, Grip grip, float previous)
        {
            this.target = target;
            this.grip = target == null && !grip.isBlock() ? Grip.NONE : grip;
            this.previous = this.grip == Grip.NONE ? 0F : previous;
        }

        public void clear()
        {
            this.set(null, Grip.NONE, 0F);
        }

        public IEntity getTarget()
        {
            return this.target;
        }

        public BlockPos getBlock()
        {
            return this.grip.block();
        }

        public boolean isInside()
        {
            return this.grip.isInside();
        }

        public boolean isPush()
        {
            return this.grip.isPush();
        }

        public boolean isSameTarget(Grasp grasp)
        {
            return this.target != null && this.target == grasp.target;
        }

        public float getWeight(float transition)
        {
            return Lerps.lerp(this.previous, this.grip.weight, transition);
        }
    }

    public record Grip(String target, float weight)
    {
        public static final Grip NONE = new Grip("", 0F);

        public String id()
        {
            return outside(this.target);
        }

        public boolean isInside()
        {
            return this.target.endsWith(INSIDE);
        }

        public boolean isPush()
        {
            return this.target.endsWith(PUSH);
        }

        public boolean isBlock()
        {
            return this.target.startsWith(BLOCK);
        }

        public BlockPos block()
        {
            if (!this.isBlock())
            {
                return null;
            }

            String[] parts = this.id().substring(BLOCK.length()).split(" ");

            try
            {
                return parts.length == 3 ? new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2])) : null;
            }
            catch (NumberFormatException e)
            {
                return null;
            }
        }
    }
}
