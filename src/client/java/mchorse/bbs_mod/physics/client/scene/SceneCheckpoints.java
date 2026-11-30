package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.physics.engine.RigMemory;

import java.util.Iterator;
import java.util.Map;
import java.util.TreeMap;
import java.util.ArrayList;
import java.util.List;

final class SceneCheckpoints
{
    static final int INTERVAL = 20;

    private static final long MAX_BYTES = 64L * 1024 * 1024;

    private static final int MAX_INTERVAL = INTERVAL << 6;

    record Checkpoint(int tick, byte[] world, RigMemory rigs, int lostAt)
    {
        long bytes()
        {
            return this.world.length + this.rigs.bytes();
        }
    }

    private final TreeMap<Integer, Checkpoint> byTick = new TreeMap<>();
    private int interval = INTERVAL;
    private long bytes;

    boolean due(int tick)
    {
        return tick > 0 && tick % this.interval == 0;
    }

    void add(Checkpoint checkpoint)
    {
        Checkpoint replaced = this.byTick.put(checkpoint.tick(), checkpoint);

        if (replaced != null)
        {
            this.bytes -= replaced.bytes();
        }

        this.bytes += checkpoint.bytes();

        while (this.bytes > MAX_BYTES && this.thin())
        {}
    }

    Checkpoint before(int tick)
    {
        Map.Entry<Integer, Checkpoint> entry = this.byTick.lowerEntry(tick);

        return entry == null ? null : entry.getValue();
    }

    Checkpoint at(int tick)
    {
        return this.byTick.get(tick);
    }

    void dropAfter(int tick)
    {
        Iterator<Checkpoint> later = this.byTick.tailMap(tick, false).values().iterator();

        while (later.hasNext())
        {
            this.bytes -= later.next().bytes();
            later.remove();
        }
    }

    List<Checkpoint> all()
    {
        return new ArrayList<>(this.byTick.values());
    }

    void clear()
    {
        this.byTick.clear();
        this.bytes = 0L;
        this.interval = INTERVAL;
    }

    private boolean thin()
    {
        if (this.interval >= MAX_INTERVAL)
        {
            return false;
        }

        this.interval *= 2;

        Iterator<Checkpoint> all = this.byTick.values().iterator();

        while (all.hasNext())
        {
            Checkpoint checkpoint = all.next();

            if (checkpoint.tick() % this.interval != 0)
            {
                this.bytes -= checkpoint.bytes();
                all.remove();
            }
        }

        return true;
    }
}
