package mchorse.bbs_mod.videodance;

import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class DanceContact
{
    private static final double UPPER = 0.25D;
    private static final double LOWER = 0.3D;
    private static final double MAX_SHIFT = 0.65D;
    private static final int[] PARENT = {-1, 0, 1, 2, 2, 4, 2, 6, 1, 8, 1, 10};

    record Actor(DanceMotion motion, List<DanceFrame> frames, Matrix3d[] rest, Vector3d scale, Vector3d[] origins, double[] yaw)
    {}

    private record Ball(Vector3d centre, double radius)
    {}

    private record Touch(Arm hand, Arm other, Vector3d target, double score, double strength)
    {}

    static final class Body
    {
        final Actor actor;
        final int tick;
        final Matrix3d[] bones = new Matrix3d[12];
        final Matrix3d transform;
        final Matrix3d inverse;
        final Vector3d shift = new Vector3d();
        final Vector3d hips;
        final double size;
        final List<Ball> core = new ArrayList<>();
        final Arm[] arms = new Arm[2];

        Body(Actor actor, int tick)
        {
            this.actor = actor;
            this.tick = tick;
            this.transform = new Matrix3d().rotationY(-actor.yaw[tick]).scale(actor.scale);
            this.inverse = new Matrix3d(this.transform).invert();
            this.size = Math.max(Math.abs(actor.scale.x), Math.abs(actor.scale.z));
            this.hips = this.point(actor.motion.points[tick][2]);

            for (int i = 0; i < this.bones.length; i++)
            {
                Vector3f r = actor.motion.rotations[tick][i];
                Matrix3d local = new Matrix3d(actor.rest[i]).rotateZYX(r.z, r.y, r.x)
                    .mul(new Matrix3d(actor.rest[i]).transpose());

                this.bones[i] = i == 0 ? local : new Matrix3d(this.bones[PARENT[i]]).mul(local);
            }

            Vector3d chest = this.point(actor.motion.points[tick][1]);

            this.add(new Vector3d(this.hips), 0.245D);
            this.add(new Vector3d(this.hips).lerp(chest, 0.5D), 0.255D);
            this.add(chest, 0.255D);
            this.add(this.point(actor.motion.points[tick][0]), 0.28D);

            for (int side = 0; side < 2; side++)
            {
                int leg = 8 + 2 * side;
                double sign = side == 0 ? 1D : -1D;
                Vector3d hip = this.offset(1, sign * 0.125D, 0D).add(this.hips);
                Vector3d knee = this.offset(leg, 0D, -0.375D).add(hip);
                Vector3d foot = this.offset(leg + 1, 0D, -0.375D).add(knee);

                this.add(new Vector3d(hip).lerp(knee, 0.5D), 0.125D);
                this.add(knee, 0.125D);
                this.add(new Vector3d(knee).lerp(foot, 0.5D), 0.125D);
                this.add(foot, 0.12D);
                this.arms[side] = new Arm(this, side, this.offset(2, sign * 0.375D, 0D).add(chest));
            }
        }

        private void add(Vector3d point, double radius)
        {
            this.core.add(new Ball(point, radius * this.size));
        }

        Vector3d point(Vector3d p)
        {
            return this.transform.transform(new Vector3d(p)).add(this.actor.origins[this.tick]);
        }

        Vector3d offset(int bone, double x, double y)
        {
            return this.transform.transform(this.bones[bone].transform(new Vector3d(x, y, 0D)));
        }

        void translate()
        {
            Vector3d local = this.inverse.transform(new Vector3d(this.shift));

            for (Vector3d point : this.actor.motion.points[this.tick])
            {
                point.add(local);
            }

            new Matrix3d(this.actor.rest[0]).transpose().transform(local);
            this.actor.motion.anchor[this.tick].add((float) local.x, (float) local.y, (float) local.z);
            this.hips.add(this.shift);

            for (Ball ball : this.core)
            {
                ball.centre.add(this.shift);
            }

            for (Arm arm : this.arms)
            {
                arm.shoulder.add(this.shift);
                arm.elbow.add(this.shift);
                arm.hand.add(this.shift);
            }
        }

        void write(int bone, Matrix3d world)
        {
            Matrix3d rest = this.actor.rest[bone];
            Matrix3d local = new Matrix3d(rest).transpose()
                .mul(new Matrix3d(this.bones[PARENT[bone]]).transpose()).mul(world).mul(rest);
            Vector3f original = this.actor.motion.rotations[this.tick][bone];
            Vector3d angles = DanceRetargeter.euler(local, new Vector3d(original));

            this.bones[bone] = world;
            this.actor.motion.rotations[this.tick][bone] = new Vector3f((float) angles.x, (float) angles.y, (float) angles.z);
        }
    }

    private static final class Arm
    {
        final Body body;
        final int side;
        final int bone;
        final Vector3d shoulder;
        final Vector3d elbow;
        final Vector3d hand;
        final Vector3d goal;
        boolean held;

        Arm(Body body, int side, Vector3d shoulder)
        {
            this.body = body;
            this.side = side;
            this.bone = 4 + 2 * side;
            this.shoulder = shoulder;
            this.elbow = body.offset(this.bone, 0D, -UPPER).add(shoulder);
            this.hand = body.offset(this.bone + 1, 0D, -LOWER).add(this.elbow);
            this.goal = new Vector3d();
        }

        void contact(Vector3d target, double strength)
        {
            this.held = true;
            this.goal.set(target).sub(this.hand).mul(strength);
        }

        void aim()
        {
            if (this.goal.lengthSquared() < 1.0E-8D)
            {
                return;
            }

            limit(this.goal, this.body.size * (this.held ? 0.32D : 0.13D));
            Vector3d wanted = this.body.inverse.transform(new Vector3d(this.hand).add(this.goal).sub(this.shoulder));

            if (wanted.lengthSquared() < 1.0E-8D)
            {
                return;
            }

            double cosine = (wanted.lengthSquared() - UPPER * UPPER - LOWER * LOWER) / (2D * UPPER * LOWER);
            double bend = Math.acos(Math.max(Math.cos(Math.toRadians(150D)), Math.min(1D, cosine)));
            Matrix3d upper = this.body.bones[this.bone];
            Vector3d straight = upper.transform(new Vector3d(0D, -UPPER - LOWER * Math.cos(bend), LOWER * Math.sin(bend)));
            Quaterniond swing = new Quaterniond().rotationTo(straight.normalize(), wanted.normalize());
            Matrix3d first = new Matrix3d().rotation(swing).mul(upper);

            this.body.write(this.bone, first);
            this.body.write(this.bone + 1, new Matrix3d(first).rotateX(-bend));
        }
    }

    static void solve(List<Actor> actors)
    {
        if (actors.size() < 2)
        {
            return;
        }

        int length = actors.get(0).motion.length();

        for (Actor actor : actors)
        {
            if (actor.motion.length() != length || !actor.scale.isFinite()
                || Math.min(Math.abs(actor.scale.x), Math.min(Math.abs(actor.scale.y), Math.abs(actor.scale.z))) < 0.001D)
            {
                return;
            }
        }

        Body[] bodies = new Body[actors.size()];
        Vector3d[] previous = new Vector3d[bodies.length];
        Vector3d[][] paths = new Vector3d[bodies.length][length];
        boolean[] cuts = new boolean[length];

        for (int i = 0; i < bodies.length; i++)
        {
            Actor actor = actors.get(i);

            for (int t = 0; t < length; t++)
            {
                paths[i][t] = new Vector3d(actor.motion.points[t][2]).mul(actor.scale).rotateY(-actor.yaw[t]).add(actor.origins[t]);
                cuts[t] |= actor.frames.get(t).cut || actor.motion.cut[t];
            }
        }

        for (int tick = 0; tick < length; tick++)
        {
            for (int i = 0; i < bodies.length; i++)
            {
                bodies[i] = new Body(actors.get(i), tick);
            }

            if (tick > 0 && !cuts[tick])
            {
                for (int i = 0; i < bodies.length; i++)
                {
                    bodies[i].shift.set(previous[i]).mul(0.35D);
                }
            }

            for (int i = 0; i < bodies.length; i++)
            {
                for (int j = i + 1; j < bodies.length; j++)
                {
                    passBy(bodies[i], bodies[j], paths[i], paths[j], cuts);
                }
            }

            for (int pass = 0; pass < 6; pass++)
            {
                boolean moved = false;

                for (int i = 0; i < bodies.length; i++)
                {
                    for (int j = i + 1; j < bodies.length; j++)
                    {
                        moved |= separate(bodies[i], bodies[j]);
                    }
                }

                if (!moved)
                {
                    break;
                }
            }

            for (int i = 0; i < bodies.length; i++)
            {
                Body body = bodies[i];

                previous[i] = body.shift;
                body.translate();
            }

            hands(bodies);
        }
    }

    private static void passBy(Body a, Body b, Vector3d[] first, Vector3d[] second, boolean[] cuts)
    {
        int tick = a.tick;
        double radius = 0.28D * (a.size + b.size);

        if (a.hips.distanceSquared(b.hips) >= radius * radius)
        {
            return;
        }

        int from = tick;
        int to = tick;

        while (from > 0 && tick - from < 6 && !cuts[from])
        {
            from--;
        }

        while (to + 1 < cuts.length && to - tick < 6 && !cuts[to + 1])
        {
            to++;
        }

        Vector3d start = new Vector3d(second[from]).sub(first[from]);
        Vector3d end = new Vector3d(second[to]).sub(first[to]);
        start.y = end.y = 0D;

        if (start.dot(end) >= 0D || start.length() < radius * 0.35D
            || end.length() < radius * 0.35D || start.distance(end) < radius * 0.5D)
        {
            return;
        }

        Vector3d direction = new Vector3d(end).sub(start).normalize();
        Vector3d normal = new Vector3d(-direction.z, 0D, direction.x);
        Vector3d gap = new Vector3d(b.hips).sub(a.hips);
        double along = gap.dot(direction);
        double offset = gap.add(b.shift).sub(a.shift).dot(normal);
        double room = Math.sqrt(Math.max(0D, radius * radius - along * along));
        double baseSide = start.dot(normal) + end.dot(normal);
        double side = Math.abs(offset) > 0.01D && (Math.abs(baseSide) < 0.01D || offset * baseSide >= 0D) ? offset : baseSide;

        if (Math.abs(offset) < room)
        {
            normal.mul(Math.copySign((room - Math.abs(offset)) * 0.5D, side));
            a.shift.sub(normal);
            b.shift.add(normal);
            limit(a.shift, MAX_SHIFT * a.size);
            limit(b.shift, MAX_SHIFT * b.size);
        }
    }

    private static boolean separate(Body a, Body b)
    {
        double size = a.size + b.size;
        double dx = b.hips.x + b.shift.x - a.hips.x - a.shift.x;
        double dz = b.hips.z + b.shift.z - a.hips.z - a.shift.z;

        if (dx * dx + dz * dz > size * size * 1.5D)
        {
            return false;
        }

        double baseDx = b.hips.x - a.hips.x;
        double baseDz = b.hips.z - a.hips.z;
        double baseLen = Math.hypot(baseDx, baseDz);
        double refX = baseLen > 0.02D ? baseDx / baseLen : 0D;
        double refZ = baseLen > 0.02D ? baseDz / baseLen : 0D;
        double worst = 0.001D;
        double vx = 0D;
        double vz = 0D;

        for (Ball left : a.core)
        {
            for (Ball right : b.core)
            {
                double dy = right.centre.y - left.centre.y;
                double radius = left.radius + right.radius;
                double square = radius * radius - dy * dy;

                if (square <= 0D)
                {
                    continue;
                }

                double x = right.centre.x + b.shift.x - left.centre.x - a.shift.x;
                double z = right.centre.z + b.shift.z - left.centre.z - a.shift.z;
                double flat = x * x + z * z;

                if (flat >= square)
                {
                    continue;
                }

                double distance = Math.sqrt(flat);
                double overlap = Math.sqrt(square) - distance;

                if (overlap > worst)
                {
                    double cx = distance > 0.0001D ? x / distance : 1D;
                    double cz = distance > 0.0001D ? z / distance : 0D;

                    if (baseLen > 0.02D && cx * refX + cz * refZ < 0D)
                    {
                        cx = refX;
                        cz = refZ;
                    }

                    worst = overlap;
                    vx = cx;
                    vz = cz;
                }
            }
        }

        if (vx == 0D && vz == 0D)
        {
            return false;
        }

        double step = worst * 0.45D;

        a.shift.add(-vx * step, 0D, -vz * step);
        b.shift.add(vx * step, 0D, vz * step);
        limit(a.shift, MAX_SHIFT * a.size);
        limit(b.shift, MAX_SHIFT * b.size);

        return true;
    }

    private static void limit(Vector3d value, double maximum)
    {
        if (value.lengthSquared() > maximum * maximum)
        {
            value.normalize(maximum);
        }
    }

    private static void hands(Body[] bodies)
    {
        List<Touch> candidates = new ArrayList<>();

        for (int i = 0; i < bodies.length; i++)
        {
            for (int j = i + 1; j < bodies.length; j++)
            {
                Body a = bodies[i];
                Body b = bodies[j];

                if (a.hips.distance(b.hips) > (a.size + b.size) * 1.1D)
                {
                    continue;
                }

                for (Arm left : a.arms)
                {
                    for (Arm right : b.arms)
                    {
                        offer(candidates, left, right, false);
                        offer(candidates, left, right, true);
                        offer(candidates, right, left, true);
                    }
                }
            }
        }

        candidates.sort(Comparator.comparingDouble(Touch::score));

        for (Touch touch : candidates)
        {
            Arm arm = touch.hand;
            Arm other = touch.other;

            if (arm.held || other != null && other.held)
            {
                continue;
            }

            if (other == null)
            {
                Vector3d surface = new Vector3d(arm.hand).sub(touch.target);

                if (surface.lengthSquared() > 1.0E-8D)
                {
                    surface.normalize(0.08D * arm.body.size);
                }

                arm.contact(surface.add(touch.target), touch.strength);
            }
            else
            {
                Vector3d midpoint = new Vector3d(arm.hand).lerp(other.hand, 0.5D);
                Vector3d edge = new Vector3d(arm.shoulder).sub(other.shoulder);

                if (edge.lengthSquared() > 1.0E-8D)
                {
                    edge.normalize((arm.body.size + other.body.size) * 0.035D);
                }

                arm.contact(new Vector3d(midpoint).add(edge), touch.strength);
                other.contact(midpoint.sub(edge), touch.strength);
            }
        }

        for (Body body : bodies)
        {
            for (Arm arm : body.arms)
            {
                for (Body other : bodies)
                {
                    if (body != other)
                    {
                        if (!arm.held && embrace(arm, other))
                        {
                            break;
                        }

                        avoid(arm, other);
                    }
                }

                arm.aim();
            }
        }
    }

    private static boolean embrace(Arm arm, Body other)
    {
        Body body = arm.body;
        double size = (body.size + other.size) * 0.5D;

        if (body.hips.distance(other.hips) > 0.95D * size)
        {
            return false;
        }

        int support = 0;

        for (int tick = body.tick - 1; tick <= body.tick + 1; tick++)
        {
            if (tick < 0 || tick >= body.actor.frames.size())
            {
                continue;
            }

            DanceFrame a = body.actor.frames.get(tick);
            DanceFrame b = other.actor.frames.get(tick);

            if (tick != body.tick && (body.actor.frames.get(Math.max(tick, body.tick)).cut
                || other.actor.frames.get(Math.max(tick, body.tick)).cut))
            {
                return false;
            }

            if (onChest(a, b, arm.side) && (onChest(b, a, 0) || onChest(b, a, 1)))
            {
                support++;
            }
        }

        if (support < 3)
        {
            return false;
        }

        Ball chest = other.core.get(2);
        Vector3d direction = new Vector3d(arm.hand).sub(chest.centre);

        if (direction.length() > 0.58D * size)
        {
            return false;
        }

        if (direction.lengthSquared() < 1.0E-8D)
        {
            direction.set(body.hips).sub(other.hips);
        }

        if (direction.lengthSquared() < 1.0E-8D)
        {
            return false;
        }

        arm.contact(direction.normalize(chest.radius + 0.07D * size).add(chest.centre), 0.65D);

        return true;
    }

    private static boolean onChest(DanceFrame a, DanceFrame b, int side)
    {
        double size = torso(b);

        if (!a.found || !b.found || !a.valid[9 + side] || size < 5D
            || a.surface != null && b.surface != null && Math.abs(a.surface.torso - b.surface.torso) > Math.max(a.surface.torso, b.surface.torso) * 0.25F)
        {
            return false;
        }

        double x = (b.x[5] + b.x[6]) * 0.375D + (b.x[11] + b.x[12]) * 0.125D;
        double y = (b.y[5] + b.y[6]) * 0.375D + (b.y[11] + b.y[12]) * 0.125D;

        return Math.hypot(a.x[9 + side] - x, a.y[9 + side] - y) < size * 0.4D;
    }

    private static void offer(List<Touch> candidates, Arm hand, Arm peer, boolean shoulder)
    {
        Body a = hand.body;
        Body b = peer.body;
        Vector3d target = shoulder ? peer.shoulder : peer.hand;
        double size = (a.size + b.size) * 0.5D;
        double gap = hand.hand.distance(target) / size;

        if (gap > (shoulder ? 0.42D : 0.7D))
        {
            return;
        }

        int joint = 9 + hand.side;
        int other = (shoulder ? 5 : 9) + peer.side;
        double error = proximity(a, b, a.tick, joint, other);

        if (error > 0.28D)
        {
            return;
        }

        int support = 1;

        for (int step = -1; step <= 1; step += 2)
        {
            for (int n = 1; n <= 3; n++)
            {
                int i = a.tick + step * n;
                int boundary = Math.max(i, i - step);

                if (i < 0 || i >= a.actor.frames.size() || a.actor.frames.get(boundary).cut
                    || b.actor.frames.get(boundary).cut || proximity(a, b, i, joint, other) > 0.28D)
                {
                    break;
                }

                support++;
            }
        }

        if (support >= 3)
        {
            double strength = Math.min(1D, (support - 2) / 3D) * Math.min(1D, (0.28D - error) / 0.1D);

            candidates.add(new Touch(hand, shoulder ? null : peer, target, error + gap * 0.25D, strength));
        }
    }

    private static double proximity(Body a, Body b, int i, int joint, int other)
    {
        DanceFrame first = a.actor.frames.get(i);
        DanceFrame second = b.actor.frames.get(i);

        if (!first.found || !second.found || !first.valid[joint] || !second.valid[other]
            || first.surface != null && second.surface != null
            && Math.abs(first.surface.torso - second.surface.torso) > Math.max(first.surface.torso, second.surface.torso) * 0.25F)
        {
            return Double.POSITIVE_INFINITY;
        }

        double scale = Math.min(torso(first), torso(second));

        return scale < 5D ? Double.POSITIVE_INFINITY
            : Math.hypot(first.x[joint] - second.x[other], first.y[joint] - second.y[other]) / scale;
    }

    private static double torso(DanceFrame frame)
    {
        if (!frame.valid[5] || !frame.valid[6] || !frame.valid[11] || !frame.valid[12])
        {
            return 0D;
        }

        return Math.hypot(frame.x[5] + frame.x[6] - frame.x[11] - frame.x[12],
            frame.y[5] + frame.y[6] - frame.y[11] - frame.y[12]) * 0.5D;
    }

    private static void avoid(Arm arm, Body other)
    {
        if (arm.held || arm.body.hips.distanceSquared(other.hips) > Math.pow(arm.body.size + other.size, 2D))
        {
            return;
        }

        Vector3d delta = new Vector3d();

        for (Ball ball : other.core)
        {
            for (int i = 1; i <= 4; i++)
            {
                if (i <= 2)
                {
                    delta.set(arm.shoulder).lerp(arm.elbow, i * 0.5D);
                }
                else
                {
                    delta.set(arm.elbow).lerp(arm.hand, (i - 2) * 0.5D);
                }

                delta.sub(ball.centre);
                double distance = delta.length();
                double overlap = ball.radius + arm.body.size * 0.09D - distance;

                if (overlap > 0D && overlap * overlap > arm.goal.lengthSquared())
                {
                    if (distance < 1.0E-6D)
                    {
                        delta.set(arm.body.hips).sub(other.hips);
                    }

                    if (delta.lengthSquared() > 1.0E-10D)
                    {
                        arm.goal.set(delta).normalize(overlap);
                    }
                }
            }
        }
    }
}
