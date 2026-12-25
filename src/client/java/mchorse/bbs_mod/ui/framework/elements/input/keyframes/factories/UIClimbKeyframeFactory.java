package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.climb.ClimbPlan;
import mchorse.bbs_mod.climb.ClimbProbe;
import mchorse.bbs_mod.climb.ClimbTimeline;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIToggle;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Vector3d;

public class UIClimbKeyframeFactory extends UIKeyframeFactory<String>
{
    public static boolean write(ReplayKeyframes keyframes, float tick)
    {
        World world = MinecraftClient.getInstance().world;
        Vec3d feet = new Vec3d(keyframes.x.interpolate(tick), keyframes.y.interpolate(tick), keyframes.z.interpolate(tick));
        double yaw = keyframes.bodyYaw.interpolate(tick);
        ClimbPlan plan = world == null ? null : ClimbProbe.find(world, feet, (float) yaw, null, Math.round(tick) * 31 + 7);

        if (plan == null)
        {
            return false;
        }

        keyframes.x.insert(tick, feet.x);
        keyframes.y.insert(tick, feet.y);
        keyframes.z.insert(tick, feet.z);
        keyframes.bodyYaw.insert(tick, yaw);
        put(keyframes, tick, plan, yaw);

        return true;
    }

    public static boolean shift(ReplayKeyframes keyframes, float tick, boolean right)
    {
        World world = MinecraftClient.getInstance().world;
        ClimbPlan plan = ClimbPlan.parse(keyframes.climb.interpolate(tick, ""));
        boolean hangs = plan != null && !plan.isJump() && plan.equals(ClimbPlan.parse(keyframes.climb.interpolate(tick - 2F, "")));
        ClimbPlan next = world == null || !hangs ? null : ClimbProbe.shift(world, plan, right, Math.round(tick) * 31 + 7);

        if (next == null)
        {
            return false;
        }

        ClimbTimeline timeline = plan.timeline();

        clear(keyframes, tick);
        keyframes.climbProgress.insert(tick - 1F, (double) timeline.toProgress(timeline.getGrab()));
        put(keyframes, tick, next, keyframes.bodyYaw.interpolate(tick));

        return true;
    }

    private static void clear(ReplayKeyframes keyframes, float tick)
    {
        float end = tick;

        for (Keyframe<String> keyframe : keyframes.climb.getKeyframes())
        {
            end = Math.max(end, keyframe.getTick());

            if (keyframe.getTick() >= tick && keyframe.getValue().isEmpty())
            {
                break;
            }
        }

        remove(keyframes.climb, tick, end);
        remove(keyframes.climbProgress, tick - 1F, end);
        remove(keyframes.x, end, end);
        remove(keyframes.y, end, end);
        remove(keyframes.z, end, end);
        remove(keyframes.bodyYaw, end, end);
    }

    private static void remove(KeyframeChannel<?> channel, float from, float to)
    {
        for (int i = channel.getKeyframes().size() - 1; i >= 0; i--)
        {
            float tick = channel.getKeyframes().get(i).getTick();

            if (tick >= from && tick <= to)
            {
                channel.remove(i);
            }
        }
    }

    private static void put(ReplayKeyframes keyframes, float tick, ClimbPlan plan, double yaw)
    {
        ClimbTimeline timeline = plan.timeline();
        float end = tick + Math.round(timeline.getLength());
        Vector3d place = plan.frame(1F).position();

        keyframes.climb.insert(tick, plan.write());
        keyframes.climbProgress.insert(tick, 0D);
        keyframes.climbProgress.insert(tick + Math.round(timeline.getLeg()), (double) timeline.toProgress(timeline.getLeg()));
        keyframes.climbProgress.insert(end, 1D);

        if (plan.open())
        {
            keyframes.climb.insert(end, "");
            keyframes.x.insert(end, place.x);
            keyframes.y.insert(end, place.y);
            keyframes.z.insert(end, place.z);
            keyframes.bodyYaw.insert(end, yaw + MathHelper.wrapDegrees(plan.yaw() - yaw));
        }
    }

    public UIClimbKeyframeFactory(Keyframe<String> keyframe, UIKeyframes editor)
    {
        super(keyframe, editor);

        UIToggle right = new UIToggle(L10n.lang("bbs.ui.film.character.climb.right_first"), (b) ->
        {
            ClimbPlan plan = ClimbPlan.parse(this.keyframe.getValue());

            if (plan != null)
            {
                this.setValue(plan.startWith(b.getValue()).write());
            }
        });

        right.tooltip(L10n.lang("bbs.ui.film.character.climb.right_first.tooltip"));
        right.valueBinding(() ->
        {
            ClimbPlan plan = ClimbPlan.parse(this.keyframe.getValue());

            right.setEnabled(plan != null);
            right.setValue(plan != null && plan.rightFirst());
        });

        this.scroll.add(right);
    }
}
