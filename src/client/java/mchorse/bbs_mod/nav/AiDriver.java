package mchorse.bbs_mod.nav;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

public final class AiDriver
{
    private AiDriver()
    {}

    public static void apply(Replay replay, Film film, float time, IEntity entity)
    {
        int ticks = (int) Math.floor(time);
        float t = time - ticks;

        if (replay == null || entity == null || replay.form.get() == null || !replay.form.get().hasAi.get())
        {
            return;
        }

        AiSimulation.Track track = AiSimulation.track(film, replay);

        if (track == null)
        {
            return;
        }

        int i = Math.max(0, Math.min(track.length() - 1, ticks));
        int j = Math.max(0, Math.min(track.length() - 1, ticks + 1));

        entity.setPosition(track.x[i] + (track.x[j] - track.x[i]) * t, track.y[i] + (track.y[j] - track.y[i]) * t, track.z[i] + (track.z[j] - track.z[i]) * t);

        float headYaw = track.headYaw[i] + (near(track.headYaw[j], track.headYaw[i]) - track.headYaw[i]) * t;

        entity.setYaw(headYaw);
        entity.setHeadYaw(headYaw);
        entity.setBodyYaw(track.yaw[i] + (near(track.yaw[j], track.yaw[i]) - track.yaw[i]) * t);
        entity.setPitch(track.pitch[i] + (track.pitch[j] - track.pitch[i]) * t);
    }

    public static void apply(Replay replay, Film film, int ticks, IEntity entity)
    {
        if (replay == null || entity == null || replay.form.get() == null || !replay.form.get().hasAi.get())
        {
            return;
        }

        AiSimulation.Track track = AiSimulation.track(film, replay);

        if (track == null)
        {
            return;
        }

        int i = Math.max(0, Math.min(track.length() - 1, ticks));

        int p = Math.max(0, i - 1);

        entity.setPosition(track.x[i], track.y[i], track.z[i]);
        entity.setPrevX(track.x[p]);
        entity.setPrevY(track.y[p]);
        entity.setPrevZ(track.z[p]);
        entity.setYaw(track.headYaw[i]);
        entity.setHeadYaw(track.headYaw[i]);
        entity.setBodyYaw(track.yaw[i]);
        entity.setPitch(track.pitch[i]);
        entity.setPrevYaw(near(track.headYaw[p], track.headYaw[i]));
        entity.setPrevHeadYaw(near(track.headYaw[p], track.headYaw[i]));
        entity.setPrevBodyYaw(near(track.yaw[p], track.yaw[i]));
        entity.setPrevPitch(track.pitch[p]);
    }

    private static float near(float previous, float current)
    {
        while (previous - current > 180F)
        {
            previous -= 360F;
        }

        while (previous - current < -180F)
        {
            previous += 360F;
        }

        return previous;
    }

    private static double wrapDegrees(double degrees)
    {
        return degrees - 360D * Math.floor((degrees + 180D) / 360D);
    }

    public static int bake(Replay replay, Film film)
    {
        AiSimulation.Track track = AiSimulation.track(film, replay);

        if (track == null)
        {
            return 0;
        }

        KeyframeChannel<Double>[] channels = new KeyframeChannel[] {replay.keyframes.x, replay.keyframes.y, replay.keyframes.z, replay.keyframes.yaw, replay.keyframes.headYaw, replay.keyframes.bodyYaw, replay.keyframes.pitch};

        for (KeyframeChannel<Double> channel : channels)
        {
            channel.removeAll();
        }

        int last = track.length() - 1;
        double previous = 0D;
        double previousHead = 0D;

        for (int tick = 0; tick <= last; tick += 2)
        {
            double yaw = track.yaw[tick];

            if (tick > 0)
            {
                while (yaw - previous > 180D)
                {
                    yaw -= 360D;
                }

                while (yaw - previous < -180D)
                {
                    yaw += 360D;
                }
            }

            previous = yaw;

            double head = tick > 0 ? previousHead + wrapDegrees(track.headYaw[tick] - previousHead) : track.headYaw[tick];

            previousHead = head;

            double[] values = {track.x[tick], track.y[tick], track.z[tick], head, head, yaw, track.pitch[tick]};

            for (int c = 0; c < channels.length; c++)
            {
                int index = channels[c].insert(tick, values[c]);
                Keyframe<Double> keyframe = channels[c].get(index);

                if (keyframe != null)
                {
                    keyframe.getInterpolation().setInterp(Interpolations.LINEAR);
                }
            }
        }

        if (replay.form.get() != null)
        {
            replay.form.get().hasAi.set(false);
        }

        return last / 2 + 1;
    }
}
