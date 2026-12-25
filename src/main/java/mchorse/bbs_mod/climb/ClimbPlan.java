package mchorse.bbs_mod.climb;

import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public record ClimbPlan(double x, double y, double z, int facing, float fromSide, float fromUp, float fromOut, float fromTurn, boolean airborne, int kind, int room, boolean rightFirst, float rightStop, float leftStop, float rightHand, float leftHand, float rightEdge, float leftEdge, int footholds, int seed, float depth, float landing, ClimbShift shift, int traits, String pose)
{
    public static final float NONE = 0F;
    public static final float ON_TOP = -1F;
    public static final float LEG_PROGRESS = 0.5F;
    public static final float FOOTHOLD = 0.25F;

    public static final int EASY = 0;
    public static final int HANG = 1;
    public static final int TALL = 2;
    public static final int SLICK = 1;
    public static final int CLUMSY = 2;
    public static final int NO_ROOM = 0;
    public static final int STANDING = 1;
    public static final int CROUCHING = 2;
    public static final int CRAWLING = 3;
    public static final float DEEPEST = 4.6F;
    public static final float FREE_FALL = 1.3F;

    public static final float HANG_UP = -1.64F;
    public static final float HANG_OUT = 0.31F;

    private static final float GRIP = -0.03F;
    private static final float GRIP_DEEP = -0.32F;
    private static final float HOP_HEIGHT = 1.35F;
    private static final float DEEP = 0.5F;
    private static final float VAULT_HEIGHT = 1.62F;
    private static final int FIELDS = 22;
    private static final int OLD_FIELDS = 20;
    private static final int SHIFT_FIELDS = 27;
    private static final int CACHED = 64;
    private static final Map<ClimbPlan, ClimbTimeline> TIMELINES = cache();
    private static final Map<String, ClimbPlan> PLANS = cache();

    private static <K, V> Map<K, V> cache()
    {
        return new LinkedHashMap<>(CACHED, 0.75F, true)
        {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest)
            {
                return this.size() > CACHED;
            }
        };
    }

    public static ClimbPlan parse(String value)
    {
        if (value == null || value.isEmpty())
        {
            return null;
        }

        synchronized (PLANS)
        {
            ClimbPlan plan = PLANS.get(value);

            if (plan == null)
            {
                plan = read(value);

                if (plan != null)
                {
                    PLANS.put(value, plan);
                }
            }

            return plan;
        }
    }

    private static ClimbPlan read(String value)
    {
        String[] parts = value.split(" ");
        String traits = "0";
        String pose = "";

        if (parts[parts.length - 1].startsWith("p"))
        {
            pose = parts[parts.length - 1].substring(1);
            parts = Arrays.copyOf(parts, parts.length - 1);
        }

        if (parts.length > 0 && parts[parts.length - 1].startsWith("k"))
        {
            traits = parts[parts.length - 1].substring(1);
            parts = Arrays.copyOf(parts, parts.length - 1);
        }

        if (parts.length != FIELDS && parts.length != OLD_FIELDS && parts.length != SHIFT_FIELDS)
        {
            return null;
        }

        try
        {
            return new ClimbPlan(
                Double.parseDouble(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Integer.parseInt(parts[3]) & 3,
                Float.parseFloat(parts[4]), Float.parseFloat(parts[5]), Float.parseFloat(parts[6]), Float.parseFloat(parts[7]),
                parts[8].equals("1"), Integer.parseInt(parts[9]), Integer.parseInt(parts[10]), parts[11].equals("1"),
                Float.parseFloat(parts[12]), Float.parseFloat(parts[13]), Float.parseFloat(parts[14]), Float.parseFloat(parts[15]),
                Float.parseFloat(parts[16]), Float.parseFloat(parts[17]), Integer.parseInt(parts[18]), Integer.parseInt(parts[19]),
                parts.length > 20 ? Float.parseFloat(parts[20]) : 0F, parts.length > 21 ? Float.parseFloat(parts[21]) : 0F,
                parts.length < SHIFT_FIELDS ? null : new ClimbShift(parts[22].equals("1"), Integer.parseInt(parts[23]), Float.parseFloat(parts[24]), Float.parseFloat(parts[25]), Float.parseFloat(parts[26])),
                Integer.parseInt(traits), pose
            );
        }
        catch (NumberFormatException e)
        {
            return null;
        }
    }

    private static String flag(boolean value)
    {
        return value ? "1" : "0";
    }

    public String write()
    {
        String plan = String.format(Locale.ROOT, "%.4f %.4f %.4f %d %.3f %.3f %.3f %.2f %s %d %d %s %.3f %.3f %.3f %.3f %.3f %.3f %d %d %.3f %.3f",
            this.x, this.y, this.z, this.facing, this.fromSide, this.fromUp, this.fromOut, this.fromTurn,
            flag(this.airborne), this.kind, this.room, flag(this.rightFirst),
            this.rightStop, this.leftStop, this.rightHand, this.leftHand, this.rightEdge, this.leftEdge, this.footholds, this.seed, this.depth, this.landing);

        if (this.shift != null)
        {
            plan += String.format(Locale.ROOT, " %s %d %.3f %.3f %.3f", flag(this.shift.right()), this.shift.corner(), this.shift.rightHand(), this.shift.leftHand(), this.shift.grip());
        }

        return plan + (this.traits == 0 ? "" : " k" + this.traits) + (this.pose.isEmpty() ? "" : " p" + this.pose);
    }

    public ClimbPlan startWith(boolean right)
    {
        return new ClimbPlan(this.x, this.y, this.z, this.facing, this.fromSide, this.fromUp, this.fromOut, this.fromTurn, this.airborne, this.kind, this.room, right,
            this.rightStop, this.leftStop, this.rightHand, this.leftHand, this.rightEdge, this.leftEdge, this.footholds, this.seed, this.depth, this.landing, this.shift, this.traits, this.pose);
    }

    public ClimbPlan with(int traits)
    {
        return new ClimbPlan(this.x, this.y, this.z, this.facing, this.fromSide, this.fromUp, this.fromOut, this.fromTurn, this.airborne, this.kind, this.room, this.rightFirst,
            this.rightStop, this.leftStop, this.rightHand, this.leftHand, this.rightEdge, this.leftEdge, this.footholds, this.seed, this.depth, this.landing, this.shift, traits, this.pose);
    }

    public ClimbPlan with(String pose)
    {
        return new ClimbPlan(this.x, this.y, this.z, this.facing, this.fromSide, this.fromUp, this.fromOut, this.fromTurn, this.airborne, this.kind, this.room, this.rightFirst,
            this.rightStop, this.leftStop, this.rightHand, this.leftHand, this.rightEdge, this.leftEdge, this.footholds, this.seed, this.depth, this.landing, this.shift, this.traits, pose);
    }

    public boolean isSlick()
    {
        return (this.traits & SLICK) != 0;
    }

    public boolean isClumsy()
    {
        return this.traits != 0;
    }

    public float rise()
    {
        return this.shift == null ? 0F : HANG_UP - this.fromUp;
    }

    public boolean isSame(ClimbPlan plan)
    {
        return plan != null && this.equals(plan.startWith(this.rightFirst));
    }

    public float grip()
    {
        return this.isDeep() ? GRIP_DEEP : this.isOver() ? -Math.min(this.depth * 0.5F, 0.12F) : GRIP;
    }

    public boolean isDeep()
    {
        return this.depth > DEEP;
    }

    public boolean isHop()
    {
        return !this.isOver() && !this.hang() && this.fromUp > -HOP_HEIGHT;
    }

    public boolean isJump()
    {
        return this.isHop() || this.isVault();
    }

    public boolean open()
    {
        return this.room != NO_ROOM;
    }

    public boolean hang()
    {
        return this.kind != EASY;
    }

    public boolean isOver()
    {
        return this.depth > 0F;
    }

    public boolean isFalling()
    {
        return this.landing <= -DEEPEST;
    }

    public boolean isVault()
    {
        return this.isOver() && !this.hang() && this.fromUp > -VAULT_HEIGHT;
    }

    public float yaw()
    {
        return this.facing * 90F;
    }

    public Vector3d world(double side, double up, double out)
    {
        double angle = Math.toRadians(this.yaw());
        double sin = Math.sin(angle);
        double cos = Math.cos(angle);

        return new Vector3d(this.x - cos * side + sin * out, this.y + up, this.z - sin * side - cos * out);
    }

    public float stop(boolean right)
    {
        return right ? this.rightStop : this.leftStop;
    }

    public float hand(boolean right)
    {
        return right ? this.rightHand : this.leftHand;
    }

    public float edge(boolean right)
    {
        return right ? this.rightEdge : this.leftEdge;
    }

    public boolean isFoothold(boolean right, float up)
    {
        int step = (int) Math.floor(-up / FOOTHOLD);

        return step >= 0 && step < ClimbProbe.FOOTHOLDS && (this.footholds >> (right ? step : step + ClimbProbe.FOOTHOLDS) & 1) != 0;
    }

    public float random(int salt)
    {
        int hash = (this.seed + salt * 0x9E3779B9) * 0x85EBCA6B;

        hash ^= hash >>> 15;
        hash *= 0xC2B2AE35;
        hash ^= hash >>> 13;

        return (hash & 0xFFFFFF) / (float) 0x1000000;
    }

    public ClimbTimeline timeline()
    {
        synchronized (TIMELINES)
        {
            return TIMELINES.computeIfAbsent(this, ClimbTimeline::new);
        }
    }

    public ClimbFrame frame(float progress)
    {
        ClimbTimeline timeline = this.timeline();

        return new ClimbFrame(this, timeline.sample(timeline.toTicks(MathUtils.clamp(progress, 0F, 1F))));
    }
}
