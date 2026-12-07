package mchorse.bbs_mod.particles.vfx.data;

import mchorse.bbs_mod.data.types.MapType;

public class VfxEventRule
{
    public enum Trigger
    {
        ON_SPAWN("on_spawn"),
        ON_DEATH("on_death"),
        ON_COLLISION("on_collision");

        public final String id;

        Trigger(String id)
        {
            this.id = id;
        }

        public static Trigger fromId(String id)
        {
            if (id != null)
            {
                for (Trigger t : values())
                {
                    if (t.id.equalsIgnoreCase(id))
                    {
                        return t;
                    }
                }
            }

            return ON_COLLISION;
        }
    }

    public boolean enabled = true;
    public Trigger trigger = Trigger.ON_COLLISION;
    public String targetEmitterId = "";
    public int spawnCount = 3;
    public float inheritVelocity = 0.25F;
    public float probability = 1F;

    public VfxEventRule()
    {}

    public VfxEventRule(Trigger trigger, String targetEmitterId, int spawnCount, float inheritVelocity, float probability)
    {
        this.trigger = trigger == null ? Trigger.ON_COLLISION : trigger;
        this.targetEmitterId = targetEmitterId == null ? "" : targetEmitterId;
        this.spawnCount = Math.max(1, spawnCount);
        this.inheritVelocity = inheritVelocity;
        this.probability = Math.max(0F, Math.min(1F, probability));
    }

    public VfxEventRule copy()
    {
        VfxEventRule copy = new VfxEventRule(this.trigger, this.targetEmitterId, this.spawnCount, this.inheritVelocity, this.probability);

        copy.enabled = this.enabled;

        return copy;
    }

    public MapType toData()
    {
        MapType map = new MapType(false);

        map.putBool("enabled", this.enabled);
        map.putString("trigger", this.trigger.id);
        map.putString("target", this.targetEmitterId);
        map.putInt("count", this.spawnCount);
        map.putFloat("inherit_velocity", this.inheritVelocity);
        map.putFloat("probability", this.probability);

        return map;
    }

    public static VfxEventRule fromData(MapType data)
    {
        if (data == null)
        {
            return new VfxEventRule();
        }

        VfxEventRule rule = new VfxEventRule(
            Trigger.fromId(data.getString("trigger", "on_collision")),
            data.getString("target", ""),
            data.getInt("count", 3),
            data.getFloat("inherit_velocity", 0.25F),
            data.getFloat("probability", 1F)
        );

        rule.enabled = data.getBool("enabled", true);

        return rule;
    }
}
