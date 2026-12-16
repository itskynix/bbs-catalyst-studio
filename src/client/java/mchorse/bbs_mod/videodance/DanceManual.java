package mchorse.bbs_mod.videodance;

import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.List;

final class DanceManual
{
    private static final class State
    {
        final Vector3d[] feet = new Vector3d[2];
        final DanceDepthKeys.Lock[] locks = new DanceDepthKeys.Lock[DanceDepthKeys.PARTS];
        final boolean[] held = new boolean[2];
        double distance = -1D;
    }

    static void solve(List<DanceContact.Actor> actors, List<DanceDepthKeys> keys, int start, double yaw)
    {
        if (actors.isEmpty() || keys.stream().allMatch(DanceDepthKeys::empty))
        {
            return;
        }

        int length = actors.get(0).motion().length();
        int count = actors.size();
        DanceContact.Body[] bodies = new DanceContact.Body[count];
        State[] states = new State[count];
        boolean[] cuts = new boolean[length + 1];
        Vector3d forward = new Vector3d(0D, 0D, 1D).rotateY(-yaw);

        for (DanceContact.Actor actor : actors)
        {
            Vector3d scale = actor.scale();

            if (actor.motion().length() != length || !scale.isFinite()
                || Math.min(Math.abs(scale.x), Math.min(Math.abs(scale.y), Math.abs(scale.z))) < 0.001D)
            {
                return;
            }

            for (int i = 0; i < length; i++)
            {
                cuts[i] |= actor.motion().cut[i] || actor.frames().get(i).cut;
            }
        }

        cuts[0] = cuts[length] = true;
        int from = 0;
        int to = 0;

        for (int t = 0; t < length; t++)
        {
            if (cuts[t])
            {
                from = t;
                to = t + 1;

                while (!cuts[to])
                {
                    to++;
                }

                Arrays.setAll(states, i -> new State());
            }

            for (int i = 0; i < count; i++)
            {
                DanceContact.Body body = new DanceContact.Body(actors.get(i), t);
                DanceDepthKeys depth = keys.get(i);
                State state = states[i];

                bodies[i] = body;
                Arrays.fill(state.held, false);

                for (int part = 0; part < DanceDepthKeys.PARTS; part++)
                {
                    DanceDepthKeys.Key key = depth.tracks.get(part).get(start + t);

                    if (key != null)
                    {
                        body.actor.motion().manual[t] = true;

                        if (key.lock() != null)
                        {
                            markBoundary(body.actor.motion(), t);
                            DanceDepthKeys.Lock link = key.lock() == DanceDepthKeys.RELEASE ? state.locks[part] : key.lock();
                            int peer = link == null || link.partner() == null ? -1 : keys.indexOf(link.partner());

                            if (peer >= 0)
                            {
                                markBoundary(actors.get(peer).motion(), t);
                            }
                        }
                    }

                    if (key != null && key.lock() != null)
                    {
                        state.locks[part] = key.lock() == DanceDepthKeys.RELEASE ? null : key.lock();

                        if (part == 0)
                        {
                            state.distance = -1D;
                        }
                        else if (part >= 3)
                        {
                            state.feet[part - 3] = null;
                        }
                    }
                }

                move(body, new Vector3d(forward).mul(depth.value(0, start + t, start + from, start + to)));
            }

            for (int i = 0; i < count; i++)
            {
                State state = states[i];
                DanceDepthKeys.Lock lock = state.locks[0];
                int partner = lock == null ? -1 : keys.indexOf(lock.partner());

                if (partner >= 0 && partner != i)
                {
                    Vector3d gap = new Vector3d(bodies[i].hips).sub(bodies[partner].hips);

                    gap.y = 0D;

                    if (state.distance < 0D)
                    {
                        state.distance = gap.length();
                    }
                    else
                    {
                        double lengthNow = gap.length();

                        if (lengthNow < 1.0E-6D)
                        {
                            gap.set(1D, 0D, 0D).rotateY(-yaw);
                        }

                        move(bodies[i], gap.normalize().mul(state.distance - lengthNow));
                    }
                }
            }

            for (int i = 0; i < count; i++)
            {
                DanceContact.Body body = bodies[i];

                for (int part = 1; part < DanceDepthKeys.PARTS; part++)
                {
                    boolean leg = part >= 3;
                    int side = (part - 1) % 2;
                    double amount = keys.get(i).value(part, start + t, start + from, start + to);

                    if (Math.abs(amount) > 1.0E-6D)
                    {
                        aim(body, part, tip(body, part).add(new Vector3d(forward).mul(amount)));
                    }

                    if (leg && states[i].locks[part] != null)
                    {
                        if (states[i].feet[side] == null)
                        {
                            Vector3d foot = tip(body, part);

                            foot.y = actors.get(i).origins()[t].y;
                            states[i].feet[side] = foot;
                        }

                        aim(body, part, states[i].feet[side]);
                    }
                }
            }

            for (int i = 0; i < count; i++)
            {
                for (int hand = 1; hand <= 2; hand++)
                {
                    DanceDepthKeys.Lock lock = states[i].locks[hand];
                    int peer = lock == null ? -1 : keys.indexOf(lock.partner());

                    if (peer < 0 || peer == i || states[i].held[hand - 1] || states[peer].held[lock.hand() - 1])
                    {
                        continue;
                    }

                    Vector3d target = tip(bodies[i], hand).lerp(tip(bodies[peer], lock.hand()), 0.5D);

                    aim(bodies[i], hand, target);
                    aim(bodies[peer], lock.hand(), target);
                    states[i].held[hand - 1] = states[peer].held[lock.hand() - 1] = true;
                }
            }
        }
    }

    private static void markBoundary(DanceMotion motion, int tick)
    {
        motion.manual[tick] = true;

        if (tick > 0)
        {
            motion.manual[tick - 1] = true;
        }
    }

    private static void move(DanceContact.Body body, Vector3d by)
    {
        if (by.lengthSquared() > 1.0E-12D)
        {
            body.shift.set(by);
            body.translate();
        }
    }

    private static Vector3d root(DanceContact.Body body, int part)
    {
        double sign = part % 2 == 1 ? 1D : -1D;

        return part < 3 ? body.point(body.actor.motion().points[body.tick][1]).add(body.offset(2, sign * 0.375D, 0D))
            : new Vector3d(body.hips).add(body.offset(1, sign * 0.125D, 0D));
    }

    static Vector3d tip(DanceContact.Body body, int part)
    {
        int bone = 2 + part * 2;

        return root(body, part).add(body.offset(bone, 0D, part < 3 ? -0.25D : -0.375D))
            .add(body.offset(bone + 1, 0D, part < 3 ? -0.3D : -0.375D));
    }

    private static void aim(DanceContact.Body body, int part, Vector3d target)
    {
        int bone = 2 + part * 2;
        boolean leg = part >= 3;
        double upper = leg ? 0.375D : 0.25D;
        double lower = leg ? 0.375D : 0.3D;
        Vector3d delta = new Vector3d(target).sub(root(body, part));
        Vector3d local = body.inverse.transform(delta);

        if (local.lengthSquared() < 1.0E-10D)
        {
            return;
        }

        Vector3d oldKnee = leg ? body.offset(bone, 0D, -upper) : null;
        Vector3d oldTip = leg ? tip(body, part) : null;
        double cosine = (local.lengthSquared() - upper * upper - lower * lower) / (2D * upper * lower);
        double bend = Math.acos(Math.max(Math.cos(Math.toRadians(leg ? 155D : 150D)), Math.min(1D, cosine))) * (leg ? 1D : -1D);
        Vector3d current = body.bones[bone].transform(new Vector3d(0D, -upper - lower * Math.cos(bend), -lower * Math.sin(bend)));
        Quaterniond swing = new Quaterniond().rotationTo(current.normalize(), local.normalize());
        Matrix3d first = new Matrix3d().rotation(swing).mul(body.bones[bone]);

        body.write(bone, first);
        body.write(bone + 1, new Matrix3d(first).rotateX(bend));

        if (leg)
        {
            Vector3d[] points = body.actor.motion().points[body.tick];

            points[3].add(body.inverse.transform(body.offset(bone, 0D, -upper).sub(oldKnee)).mul(0.5D));
            points[4].add(body.inverse.transform(tip(body, part).sub(oldTip)).mul(0.5D));
        }
    }
}
