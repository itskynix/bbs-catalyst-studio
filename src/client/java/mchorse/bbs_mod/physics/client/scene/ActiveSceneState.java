package mchorse.bbs_mod.physics.client.scene;

import java.util.Map;
import java.util.TreeMap;

public final class ActiveSceneState
{
    public static final int FULL_RATE = 12;

    public record Event(float strength, float stagger, boolean knockdown)
    {
        Event merge(Event next)
        {
            return new Event(Float.isNaN(next.strength) ? this.strength : next.strength, Math.max(this.stagger, next.stagger), this.knockdown || next.knockdown);
        }
    }

    private final TreeMap<Integer, Event> events = new TreeMap<>();
    private int tick;
    private int slots;
    private int used;

    public void begin(int tick)
    {
        this.tick = tick;
        this.used = this.slots;
        this.slots = 0;
    }

    public int getTick()
    {
        return this.tick;
    }

    public int getUsed()
    {
        return this.used;
    }

    public int take()
    {
        return this.slots++;
    }

    public static int interval(int slot)
    {
        return slot < FULL_RATE ? 1 : slot < FULL_RATE * 2 ? 2 : 4;
    }

    public void add(int tick, Event event)
    {
        this.events.merge(tick, event, Event::merge);
    }

    public boolean hasEvents()
    {
        return !this.events.isEmpty();
    }

    public Event now()
    {
        return this.events.isEmpty() ? null : this.events.get(this.tick);
    }

    public float strength()
    {
        if (this.events.isEmpty())
        {
            return Float.NaN;
        }

        for (Map.Entry<Integer, Event> entry = this.events.floorEntry(this.tick); entry != null; entry = this.events.lowerEntry(entry.getKey()))
        {
            float strength = entry.getValue().strength();

            if (!Float.isNaN(strength))
            {
                return strength < 0F ? Float.NaN : strength;
            }
        }

        return Float.NaN;
    }

    public void clear()
    {
        this.events.clear();
    }
}
