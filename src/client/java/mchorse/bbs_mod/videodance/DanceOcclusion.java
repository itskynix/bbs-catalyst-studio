package mchorse.bbs_mod.videodance;

import org.joml.Vector3d;

import java.util.List;

final class DanceOcclusion
{
    private static final int WINDOW = 10;
    private static final int[] JOINTS = {7, 8, 9, 10, 13, 14, 15, 16};

    enum State
    {
        VISIBLE, UNCERTAIN, BEHIND_TORSO, BEHIND_LEG, OTHER_PERSON, OUTSIDE, UNKNOWN
    }

    private final State[][] states;
    private final List<DanceFrame> frames;
    private final List<DanceFrame> raw;

    DanceOcclusion(DanceSlot slot, List<DanceSlot> slots)
    {
        this.frames = slot.frames;
        this.raw = slot.raw;
        this.states = new State[slot.frames.size()][DanceFrame.JOINTS];

        for (int i = 0; i < this.states.length; i++)
        {
            for (int joint : JOINTS)
            {
                this.states[i][joint] = classify(slot, slots, i, joint);
            }
        }
    }

    State state(int frame, int joint)
    {
        return this.states[frame][joint];
    }

    boolean behindTorso(int frame, int wrist)
    {
        return this.states[frame][wrist] == State.BEHIND_TORSO;
    }

    double coverage(int index, int wrist)
    {
        if (this.behindTorso(index, wrist))
        {
            return 1D;
        }

        DanceFrame frame = this.frames.get(index);
        DanceFrame source = this.raw.get(index);

        if (frame.surface != null && (frame.surface.foreground[wrist] || frame.surface.covered[wrist]))
        {
            return 0D;
        }

        if (!frame.valid[wrist] || !source.valid[wrist] || frame.x[wrist] != source.x[wrist]
            || frame.y[wrist] != source.y[wrist] || separation(frame, wrist) <= 0.04D
            || !torso(frame, frame.x[wrist], frame.y[wrist]))
        {
            return 0D;
        }

        double weight = 0D;
        int support = 0;

        for (int step = -1; step <= 1; step += 2)
        {
            for (int n = 1; n <= 3; n++)
            {
                int i = index + step * n;

                if (i < 0 || i >= this.states.length || this.frames.get(Math.max(i, i - step)).cut)
                {
                    break;
                }

                if (this.behindTorso(i, wrist))
                {
                    weight = Math.max(weight, 1D - n * 0.25D);
                    break;
                }

                DanceFrame near = this.frames.get(i);

                if (!near.found || !near.valid[wrist] || separation(near, wrist) < 0.06D)
                {
                    break;
                }

                if (near.depthConfidence[wrist] >= 0.25F)
                {
                    support++;
                }
            }
        }

        if (support >= 2 && frame.depthConfidence[wrist] >= 0.25F)
        {
            weight = Math.max(weight, Math.min(1D, (separation(frame, wrist) - 0.04D) / 0.1D));
        }

        return weight;
    }

    void resolve(Vector3d[][] points)
    {
        for (int i = 0; i < points.length; i++)
        {
            Vector3d[] p = points[i];

            for (int joint : JOINTS)
            {
                State state = this.states[i][joint];
                double target;

                if (state == State.BEHIND_TORSO)
                {
                    Vector3d shoulders = new Vector3d(p[5]).add(p[6]).mul(0.5D);
                    Vector3d hips = new Vector3d(p[11]).add(p[12]).mul(0.5D);

                    target = Math.min(p[joint].z, surface(p[joint], shoulders, hips) - 0.14D);
                }
                else if (state == State.BEHIND_LEG)
                {
                    int a = joint % 2 == 1 ? 12 : 11;
                    double thigh = DanceRetargeter.segment(p[joint].x, p[joint].y, p[a].x, p[a].y, p[a + 2].x, p[a + 2].y);
                    double shin = DanceRetargeter.segment(p[joint].x, p[joint].y, p[a + 2].x, p[a + 2].y, p[a + 4].x, p[a + 4].y);

                    if (shin < thigh && this.frames.get(i).valid[a + 4])
                    {
                        a += 2;
                    }

                    target = Math.min(p[joint].z, surface(p[joint], p[a], p[a + 2]) - 0.1D);
                }
                else if ((state == State.OTHER_PERSON || state == State.UNCERTAIN) && !this.frames.get(i).valid[joint])
                {
                    int root = joint <= 10 ? 5 + (joint - 7) % 2 : 11 + (joint - 13) % 2;
                    int left = neighbor(this.frames, i, joint, root, -1);
                    int right = neighbor(this.frames, i, joint, root, 1);

                    if (left < 0 || right < 0)
                    {
                        continue;
                    }

                    target = p[root].z - relative(this.frames.get(left).z, this.frames.get(right).z, joint, root, (i - left) / (double) (right - left));
                }
                else
                {
                    continue;
                }

                move(p, joint, target);
            }
        }
    }

    private static double surface(Vector3d point, Vector3d a, Vector3d b)
    {
        double x = b.x - a.x;
        double y = b.y - a.y;
        double t = ((point.x - a.x) * x + (point.y - a.y) * y) / Math.max(1.0E-9D, x * x + y * y);

        return a.z + (b.z - a.z) * Math.max(0D, Math.min(1D, t));
    }

    private static void move(Vector3d[] p, int joint, double target)
    {
        boolean arm = joint <= 10;
        boolean upper = joint <= 8 || joint == 13 || joint == 14;
        double length = arm ? (upper ? 0.29D : 0.26D) : (upper ? 0.42D : 0.40D);
        double parent = p[joint - 2].z;
        double previous = p[joint].z;

        p[joint].z = Math.max(parent - length, Math.min(parent + length, target));

        if (upper)
        {
            p[joint + 2].z += p[joint].z - previous;
        }
    }

    private static State classify(DanceSlot slot, List<DanceSlot> slots, int index, int joint)
    {
        DanceFrame frame = slot.frames.get(index);
        DanceFrame raw = slot.raw.get(index);
        int root = joint <= 10 ? 5 + (joint - 7) % 2 : 11 + (joint - 13) % 2;

        if (!frame.found || !frame.valid[root] || frame.width <= 0F || frame.height <= 0F)
        {
            return State.UNKNOWN;
        }

        if (frame.surface != null && frame.valid[joint] && raw.valid[joint]
            && frame.x[joint] == raw.x[joint] && frame.y[joint] == raw.y[joint])
        {
            if (frame.surface.covered[joint])
            {
                return State.OTHER_PERSON;
            }

            if (frame.surface.foreground[joint])
            {
                return State.VISIBLE;
            }
        }

        if (frame.valid[joint] && (!raw.valid[joint] || frame.x[joint] != raw.x[joint]
            || frame.y[joint] != raw.y[joint] || raw.depthConfidence[joint] >= 0.25F))
        {
            return State.VISIBLE;
        }

        int left = neighbor(slot.frames, index, joint, root, -1);
        int right = neighbor(slot.frames, index, joint, root, 1);
        boolean both = left >= 0 && right >= 0;

        if (!both && (frame.valid[joint] || left < 0 && right < 0))
        {
            return frame.valid[joint] ? State.UNCERTAIN : State.UNKNOWN;
        }

        DanceFrame a = slot.frames.get(left >= 0 ? left : right);
        DanceFrame b = slot.frames.get(right >= 0 ? right : left);
        double fraction = both ? (index - left) / (double) (right - left) : 0D;
        double x = frame.x[root] + relative(a.x, b.x, joint, root, fraction);
        double y = frame.y[root] + relative(a.y, b.y, joint, root, fraction);

        if (x < 2D || x >= frame.width - 2D || y < 2D || y >= frame.height - 2D)
        {
            return State.OUTSIDE;
        }

        for (DanceSlot other : slots)
        {
            if (other != slot && other.raw != null && index < other.raw.size())
            {
                DanceFrame peer = other.raw.get(index);

                if (frame.surface != null && peer.surface != null
                    && frame.surface.torso - peer.surface.torso > frame.surface.noise + peer.surface.noise)
                {
                    continue;
                }

                if (peer.found && (torso(peer, x, y) || limb(peer, 5, x, y) || limb(peer, 6, x, y)
                    || limb(peer, 11, x, y) || limb(peer, 12, x, y)))
                {
                    return State.OTHER_PERSON;
                }
            }
        }

        boolean arm = joint <= 10;
        int opposite = root == 11 ? 12 : 11;

        if (!(arm ? torso(frame, x, y) : limb(frame, opposite, x, y)))
        {
            return State.UNKNOWN;
        }

        double before = separation(a, joint);
        double after = separation(b, joint);

        if (frame.valid[joint])
        {
            if (before < 0.06D || after < 0.06D || a.depthConfidence[joint] < 0.25F
                || b.depthConfidence[joint] < 0.25F || Math.hypot(frame.x[joint] - x, frame.y[joint] - y) > size(frame) * 0.25D)
            {
                return State.UNCERTAIN;
            }
        }
        else if (before < -0.06D && after < -0.06D || !both && before < 0.04D)
        {
            return State.UNCERTAIN;
        }

        return arm ? State.BEHIND_TORSO : State.BEHIND_LEG;
    }

    private static double separation(DanceFrame frame, int joint)
    {
        int other = joint % 2 == 1 ? joint + 1 : joint - 1;

        if (joint >= 13 && frame.valid[other])
        {
            return frame.z[joint] - frame.z[other];
        }

        int a = joint <= 10 ? 5 : 11;

        return frame.z[joint] - (frame.z[a] + frame.z[a + 1]) * 0.5D;
    }

    private static int neighbor(List<DanceFrame> frames, int index, int joint, int root, int step)
    {
        for (int n = 1; n <= WINDOW; n++)
        {
            int i = index + step * n;

            if (i < 0 || i >= frames.size() || frames.get(Math.max(i, i - step)).cut)
            {
                break;
            }

            DanceFrame frame = frames.get(i);

            if (frame.found && frame.valid[joint] && frame.valid[root])
            {
                return i;
            }
        }

        return -1;
    }

    private static double relative(float[] a, float[] b, int joint, int root, double t)
    {
        return (a[joint] - a[root]) * (1D - t) + (b[joint] - b[root]) * t;
    }

    private static double size(DanceFrame f)
    {
        if (!f.valid[5] || !f.valid[6] || !f.valid[11] || !f.valid[12])
        {
            return 0D;
        }

        return Math.hypot(f.x[5] + f.x[6] - f.x[11] - f.x[12], f.y[5] + f.y[6] - f.y[11] - f.y[12]) * 0.5D;
    }

    private static boolean torso(DanceFrame f, double x, double y)
    {
        double length = size(f);

        if (length < 4D)
        {
            return false;
        }

        double sx = (f.x[5] + f.x[6]) * 0.5D;
        double sy = (f.y[5] + f.y[6]) * 0.5D;
        double dx = ((f.x[11] + f.x[12]) * 0.5D - sx) / length;
        double dy = ((f.y[11] + f.y[12]) * 0.5D - sy) / length;
        double t = ((x - sx) * dx + (y - sy) * dy) / length;
        double shoulders = Math.abs((f.x[5] - f.x[6]) * dy - (f.y[5] - f.y[6]) * dx);
        double hips = Math.abs((f.x[11] - f.x[12]) * dy - (f.y[11] - f.y[12]) * dx);
        double width = (shoulders * (1D - t) + hips * t) * 0.5D + length * 0.08D;

        return t >= -0.05D && t <= 1.05D && Math.abs((x - sx) * dy - (y - sy) * dx) <= width;
    }

    private static boolean limb(DanceFrame f, int root, double x, double y)
    {
        double radius = size(f) * 0.16D;

        for (int a = root; a <= root + 2; a += 2)
        {
            int b = a + 2;

            if (f.valid[a] && f.valid[b] && DanceRetargeter.segment(x, y, f.x[a], f.y[a], f.x[b], f.y[b]) < radius)
            {
                return true;
            }
        }

        return false;
    }
}
