package mchorse.bbs_mod.videodance;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

final class DanceDepthKeys
{
    static final int PARTS = 5;
    private static final int FADE = 8;

    record Lock(DanceDepthKeys partner, int hand)
    {}

    record Key(Double amount, Lock lock)
    {}

    private record Change(int part, int frame, Key before, Key after)
    {}

    static final Lock RELEASE = new Lock(null, -1);

    final List<TreeMap<Integer, Key>> tracks = new ArrayList<>();
    private final Deque<Change> past = new ArrayDeque<>();
    private final Deque<Change> future = new ArrayDeque<>();

    DanceDepthKeys()
    {
        for (int i = 0; i < PARTS; i++)
        {
            this.tracks.add(new TreeMap<>());
        }
    }

    boolean empty()
    {
        return this.tracks.stream().allMatch(Map::isEmpty);
    }

    boolean canUndo()
    {
        return !this.past.isEmpty();
    }

    boolean canRedo()
    {
        return !this.future.isEmpty();
    }

    void clear()
    {
        this.tracks.forEach(Map::clear);
        this.past.clear();
        this.future.clear();
    }

    void forget(DanceDepthKeys partner)
    {
        for (TreeMap<Integer, Key> track : this.tracks)
        {
            track.replaceAll((frame, key) -> key.lock != null && key.lock.partner == partner ? new Key(key.amount, RELEASE) : key);
        }

        this.past.clear();
        this.future.clear();
    }

    void depth(int part, int frame, double value)
    {
        Key old = this.tracks.get(part).get(frame);
        double limit = part == 0 ? 6D : 1.5D;

        this.edit(part, frame, new Key(Math.max(-limit, Math.min(limit, value)), old == null ? null : old.lock));
    }

    void lock(int part, int frame, Lock lock)
    {
        Key old = this.tracks.get(part).get(frame);

        this.edit(part, frame, new Key(old == null ? null : old.amount, lock));
    }

    void edit(int part, int frame, Key key)
    {
        Key old = this.tracks.get(part).get(frame);

        if (Objects.equals(old, key))
        {
            return;
        }

        this.past.push(new Change(part, frame, old, key));
        this.future.clear();
        this.put(part, frame, key);
    }

    private void put(int part, int frame, Key key)
    {
        if (key == null)
        {
            this.tracks.get(part).remove(frame);
        }
        else
        {
            this.tracks.get(part).put(frame, key);
        }
    }

    int restore(boolean redo)
    {
        Deque<Change> source = redo ? this.future : this.past;

        if (source.isEmpty())
        {
            return -1;
        }

        Change change = source.pop();

        this.put(change.part, change.frame, redo ? change.after : change.before);
        (redo ? this.past : this.future).push(change);

        return change.frame;
    }

    Lock active(int part, int frame, int start)
    {
        TreeMap<Integer, Key> track = this.tracks.get(part);
        Map.Entry<Integer, Key> entry = track.floorEntry(frame);

        while (entry != null && entry.getKey() >= start)
        {
            Lock lock = entry.getValue().lock;

            if (lock != null)
            {
                return lock == RELEASE ? null : lock;
            }

            entry = track.lowerEntry(entry.getKey());
        }

        return null;
    }

    double value(int part, int frame, int start, int end)
    {
        TreeMap<Integer, Key> track = this.tracks.get(part);
        Map.Entry<Integer, Key> a = track.floorEntry(frame);
        Map.Entry<Integer, Key> b = track.higherEntry(frame);

        while (a != null && a.getValue().amount == null)
        {
            a = track.lowerEntry(a.getKey());
        }

        while (b != null && b.getValue().amount == null)
        {
            b = track.higherEntry(b.getKey());
        }

        boolean left = a != null && a.getKey() >= start;
        boolean right = b != null && b.getKey() < end;

        if (!left && !right)
        {
            return 0D;
        }

        int from = left ? a.getKey() : b.getKey() - FADE;
        int to = right ? b.getKey() : a.getKey() + FADE;
        double t = Math.max(0D, Math.min(1D, (frame - from) / (double) (to - from)));

        t = t * t * (3D - 2D * t);

        return (left ? a.getValue().amount * (1D - t) : 0D) + (right ? b.getValue().amount * t : 0D);
    }
}
