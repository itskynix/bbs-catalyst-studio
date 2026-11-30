package mchorse.bbs_mod.physics.collision;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public record FormCollision(Map<String, CollisionSlot> slots)
{
    public static final String SELF = "";

    public static final FormCollision EMPTY = new FormCollision(Collections.emptyMap());

    public FormCollision
    {
        slots = slots == null ? Collections.emptyMap() : Collections.unmodifiableMap(new LinkedHashMap<>(slots));
    }

    public boolean isEmpty()
    {
        return this.slots.isEmpty();
    }

    public CollisionSlot get(String slot)
    {
        return this.slots.getOrDefault(slot, CollisionSlot.NONE);
    }

    public FormCollision with(String slot, CollisionSlot value)
    {
        Map<String, CollisionSlot> slots = new LinkedHashMap<>(this.slots);

        if (value == null || value.isEmpty())
        {
            slots.remove(slot);
        }
        else
        {
            slots.put(slot, value);
        }

        return new FormCollision(slots);
    }
}
