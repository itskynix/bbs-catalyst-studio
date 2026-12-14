package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector3d;

public class ReplayLookAtNatural
{
    private static final float PITCH_LIMIT = 40F;
    private static final float COMFORT = 0.75F;
    private static final float REACH_FULL = 120F;
    private static final float REACH_NONE = 170F;
    private static final float STILL_SPEED = 0.02F;
    private static final float WALK_SPEED = 0.08F;

    public static float[] solve(Replay replay, Targets targets, int tick, Vector3d position, double eye, float[] base, float limit, boolean head, boolean pitching)
    {
        if (targets.get(tick) == null)
        {
            return null;
        }

        int window = replay.lookAtSmooth.get();
        boolean turnBody = replay.lookAtBody.get();
        Sample neck = sample(replay, targets, tick, window, position, eye, !head || turnBody);
        Sample torso = turnBody || !head ? sample(replay, targets, tick, window * 2, position, eye, true) : null;
        float recordedHead = MathHelper.wrapDegrees(base[1] - base[2]);
        float recordedYaw = MathHelper.wrapDegrees(base[0] - base[2]);
        float body = base[2];
        float headRel = recordedHead;
        float yawRel = recordedYaw;
        float pitch = base[3];

        if (!head)
        {
            body += torso.rel;
        }
        else
        {
            float turn = 0F;

            if (torso != null)
            {
                float desired = recordedHead + torso.offset;
                float excess = Math.max(0F, Math.abs(desired) - limit * COMFORT) * Math.signum(desired);

                turn = excess * still(replay.keyframes, tick);
            }

            float change = softLimit(recordedHead + neck.offset - turn, limit) - softLimit(recordedHead, limit);

            headRel = recordedHead + change;
            yawRel = recordedYaw + change;
            body += turn;

            if (pitching)
            {
                pitch += neck.pitchOffset;
            }
        }

        return new float[] {body + yawRel, body + headRel, body, pitch};
    }

    private static Sample sample(Replay replay, Targets targets, int tick, int window, Vector3d position, double eye, boolean turning)
    {
        ReplayKeyframes keys = replay.keyframes;
        Sample sample = new Sample();
        float total = 0F;
        float unwrapped = Float.NaN;

        for (int i = window - 1; i >= 0; i--)
        {
            int at = Math.max(0, tick - i);
            double sin = Math.sin(Math.PI * (i + 0.5D) / window);
            float kernel = (float) (sin * sin);
            Vector3d target = targets.get(at);

            total += kernel;

            if (target == null)
            {
                continue;
            }

            double dx = target.x - (position.x + keys.x.interpolate((float) at) - keys.x.interpolate((float) tick));
            double dy = target.y - (position.y + keys.y.interpolate((float) at) - keys.y.interpolate((float) tick) + eye);
            double dz = target.z - (position.z + keys.z.interpolate((float) at) - keys.z.interpolate((float) tick));
            double distance = Math.sqrt(dx * dx + dz * dz);
            float body = keys.bodyYaw.interpolate((float) at).floatValue();
            float aim = distance < 1.0E-4D ? body : (float) Math.toDegrees(Math.atan2(dz, dx)) - 90F;
            float wrapped = MathHelper.wrapDegrees(aim - body);

            unwrapped = Float.isNaN(unwrapped) ? wrapped : unwrapped + MathHelper.wrapDegrees(wrapped - unwrapped);

            float canTurn = turning ? still(keys, at) : 0F;
            float reach = 1F - smoothstep(REACH_FULL, REACH_NONE, Math.abs(wrapped));
            float rel = MathHelper.lerp(canTurn, wrapped, unwrapped);
            float weight = keys.lookAtWeight.isEmpty() ? 1F : MathHelper.clamp(keys.lookAtWeight.interpolate((float) at).floatValue(), 0F, 1F);
            float pull = kernel * weight * MathHelper.lerp(canTurn, reach, 1F);
            float recordedHead = MathHelper.wrapDegrees(keys.headYaw.interpolate((float) at).floatValue() - body);
            float recordedPitch = keys.pitch.interpolate((float) at).floatValue();
            float aimPitch = softLimit((float) -Math.toDegrees(Math.atan2(dy, distance)), PITCH_LIMIT);

            sample.rel += pull * rel;
            sample.offset += pull * (rel - recordedHead);
            sample.pitchOffset += pull * (aimPitch - recordedPitch);
        }

        sample.rel /= total;
        sample.offset /= total;
        sample.pitchOffset /= total;

        return sample;
    }

    private static float still(ReplayKeyframes keys, int tick)
    {
        float before = Math.max(0, tick - 1);
        double dx = keys.x.interpolate(before + 1F) - keys.x.interpolate(before);
        double dz = keys.z.interpolate(before + 1F) - keys.z.interpolate(before);

        return 1F - smoothstep(STILL_SPEED, WALK_SPEED, (float) Math.sqrt(dx * dx + dz * dz));
    }

    private static float smoothstep(float from, float to, float value)
    {
        float t = MathHelper.clamp((value - from) / (to - from), 0F, 1F);

        return t * t * (3F - 2F * t);
    }

    private static float softLimit(float value, float limit)
    {
        float knee = limit * 0.7F;
        float abs = Math.abs(value);

        if (abs <= knee || limit <= 0F)
        {
            return MathHelper.clamp(value, -limit, limit);
        }

        float rest = limit - knee;

        return Math.signum(value) * (knee + rest * (float) Math.tanh((abs - knee) / rest));
    }

    public interface Targets
    {
        public Vector3d get(int tick);
    }

    private static class Sample
    {
        public float rel;
        public float offset;
        public float pitchOffset;
    }
}
