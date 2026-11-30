package mchorse.bbs_mod.film;

import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.film.replays.ReplayCrowdGlance;
import mchorse.bbs_mod.film.replays.ReplayKeyframes;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;

import java.util.Map;
import java.util.WeakHashMap;

public class ReplayCrowdGlanceDriver
{
    private static final int IDLE = 0;
    private static final int GLANCING = 1;
    private static final int RETURNING = 2;

    private static final double MAX_PITCH = 60D;

    private static final int MAX_REPLAY = 24000;

    private static final double DEFAULT_EYE = 1.62D;

    private static final Map<IEntity, State> STATES = new WeakHashMap<>();

    private static class State
    {
        public Replay replay;
        public Replay target;
        public long settings;
        public int tick = Integer.MIN_VALUE;

        public int phase = IDLE;
        public int held;
        public int rest;
        public double weight;
        public double aimYaw;
        public double aimPitch;

        public double prevWeight;
        public double prevAimYaw;
        public double prevAimPitch;

        public void reset(Replay replay, Replay target, long settings)
        {
            this.replay = replay;
            this.target = target;
            this.settings = settings;
            this.tick = Integer.MIN_VALUE;
            this.phase = IDLE;
            this.held = 0;
            this.rest = 0;
            this.weight = 0D;
            this.aimYaw = 0D;
            this.aimPitch = 0D;
            this.prevWeight = 0D;
            this.prevAimYaw = 0D;
            this.prevAimPitch = 0D;
        }
    }

    public static void apply(Replay replay, Film film, int ticks, IEntity entity)
    {
        if (replay == null || entity == null)
        {
            return;
        }

        ReplayCrowdGlance glance = replay.crowdGlance;

        if (!glance.enabled.get() || film == null)
        {
            STATES.remove(entity);

            return;
        }

        Replay target = find(film, glance.target.get());

        if (target == replay)
        {
            target = null;
        }

        State state = STATES.computeIfAbsent(entity, (e) -> new State());
        long settings = settings(glance);

        if (state.replay != replay || state.target != target || state.settings != settings || ticks < state.tick)
        {
            state.reset(replay, target, settings);
        }

        if (ticks != state.tick)
        {
            int from = state.tick == Integer.MIN_VALUE ? Math.max(0, ticks - MAX_REPLAY) : state.tick + 1;

            if (ticks - from > MAX_REPLAY)
            {
                state.reset(replay, target, settings);
                from = Math.max(0, ticks - MAX_REPLAY);
            }

            Places places = new Places(film);

            for (int t = from; t <= ticks; t++)
            {
                step(state, film, places, replay, target, glance, t);
            }

            state.tick = ticks;
        }

        if (state.weight <= 0D && state.prevWeight <= 0D)
        {
            return;
        }

        double head = entity.getHeadYaw();
        double pitch = entity.getPitch();
        double prevHead = entity.getPrevHeadYaw();
        double prevPitch = entity.getPrevPitch();
        double eased = ease(state.weight);
        double prevEased = ease(state.prevWeight);

        entity.setHeadYaw((float) (head + wrap(state.aimYaw - head) * eased));
        entity.setPitch((float) (pitch + (state.aimPitch - pitch) * eased));
        entity.setPrevHeadYaw((float) (prevHead + wrap(state.prevAimYaw - prevHead) * prevEased));
        entity.setPrevPitch((float) (prevPitch + (state.prevAimPitch - prevPitch) * prevEased));
    }

    private static void step(State state, Film film, Places places, Replay replay, Replay target, ReplayCrowdGlance glance, int t)
    {
        double[] self = places.at(replay, t);

        if (target == null)
        {
            target = nearest(film, places, replay, self, t, glance.radius.get());
        }

        double[] other = target == null ? null : places.at(target, target.getTick(t));

        double dx = other == null ? 0D : other[0] - self[0];
        double feet = other == null ? 1.0E6D : other[1] - self[1];
        double dz = other == null ? 0D : other[2] - self[2];
        double flat = Math.sqrt(dx * dx + dz * dz);
        double body = self[3];

        double dy = target == null ? 0D : feet + eye(target) - eye(replay);

        double yaw = flat < 1.0E-4D ? body : Math.toDegrees(Math.atan2(dz, dx)) - 90D;
        boolean inside = Math.sqrt(flat * flat + feet * feet) <= glance.radius.get();
        boolean reachable = Math.abs(wrap(yaw - body)) <= glance.maxNeckAngle.get();
        double speed = 1D / Math.max(1, glance.blendTicks.get());

        state.prevWeight = state.weight;
        state.prevAimYaw = state.aimYaw;
        state.prevAimPitch = state.aimPitch;

        if (state.phase == IDLE)
        {
            if (state.rest > 0)
            {
                state.rest = inside ? state.rest - 1 : 0;
            }

            if (state.rest == 0 && inside && reachable)
            {
                state.phase = GLANCING;
                state.held = 0;
            }
        }
        else if (state.phase == GLANCING)
        {
            state.held += 1;

            if (state.held > glance.duration.get() || !inside || !reachable)
            {
                state.phase = RETURNING;
            }
        }

        if (state.phase == GLANCING)
        {
            state.aimYaw = yaw;
            state.aimPitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, -Math.toDegrees(Math.atan2(dy, flat))));
            state.weight = Math.min(1D, state.weight + speed);

            if (state.prevWeight <= 0D)
            {
                state.prevAimYaw = state.aimYaw;
                state.prevAimPitch = state.aimPitch;
            }
        }
        else if (state.phase == RETURNING)
        {
            state.weight = Math.max(0D, state.weight - speed);

            if (state.weight <= 0D)
            {
                state.phase = IDLE;
                state.rest = glance.cooldownTicks.get();
            }
        }
    }

    private static Replay nearest(Film film, Places places, Replay replay, double[] self, int t, float radius)
    {
        Replay best = null;
        double distance = radius * radius;

        for (Replay other : film.replays.getList())
        {
            if (other == replay || !other.enabled.get())
            {
                continue;
            }

            double[] at = places.at(other, other.getTick(t));
            double dx = at[0] - self[0];
            double dy = at[1] - self[1];
            double dz = at[2] - self[2];
            double d = dx * dx + dy * dy + dz * dz;

            if (d <= distance)
            {
                best = other;
                distance = d;
            }
        }

        return best;
    }

    private static final class Places
    {
        private final Film film;
        private final Map<Replay, mchorse.bbs_mod.nav.AiSimulation.Track> tracks = new java.util.HashMap<>();

        Places(Film film)
        {
            this.film = film;
        }

        double[] at(Replay replay, int t)
        {
            Form form = replay.form.get();

            if (form != null && form.hasAi.get())
            {
                mchorse.bbs_mod.nav.AiSimulation.Track track = this.tracks.computeIfAbsent(replay, (r) -> mchorse.bbs_mod.nav.AiSimulation.track(this.film, r));

                if (track != null)
                {
                    int i = Math.max(0, Math.min(track.length() - 1, t));

                    return new double[] {track.x[i], track.y[i], track.z[i], track.yaw[i]};
                }
            }

            ReplayKeyframes keys = replay.keyframes;

            return new double[] {keys.x.interpolateDouble(t), keys.y.interpolateDouble(t), keys.z.interpolateDouble(t), keys.bodyYaw.interpolateDouble(t)};
        }
    }

    private static double eye(Replay replay)
    {
        Form form = replay.form.get();

        return form == null ? DEFAULT_EYE : form.hitboxHeight.get() * form.hitboxEyeHeight.get();
    }

    private static double ease(double weight)
    {
        return weight * weight * (3D - 2D * weight);
    }

    private static double wrap(double degrees)
    {
        return degrees - 360D * Math.floor((degrees + 180D) / 360D);
    }

    private static long settings(ReplayCrowdGlance glance)
    {
        long hash = Float.floatToIntBits(glance.radius.get());

        hash = hash * 31 + glance.duration.get();
        hash = hash * 31 + Float.floatToIntBits(glance.maxNeckAngle.get());
        hash = hash * 31 + glance.blendTicks.get();
        hash = hash * 31 + glance.cooldownTicks.get();

        return hash;
    }

    private static Replay find(Film film, String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        for (Replay replay : film.replays.getList())
        {
            if (replay.getId().equals(id))
            {
                return replay;
            }
        }

        return null;
    }
}
