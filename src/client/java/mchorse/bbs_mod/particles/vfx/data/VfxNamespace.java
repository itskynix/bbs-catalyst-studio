package mchorse.bbs_mod.particles.vfx.data;

public enum VfxNamespace
{
    USER_1("User.Param1", 1),
    USER_2("User.Param2", 2),
    USER_3("User.Param3", 3),
    USER_4("User.Param4", 4),
    USER_5("User.Param5", 5),
    USER_6("User.Param6", 6),
    PARTICLE_NORMALIZED_AGE("Particles.NormalizedAge", 0),
    PARTICLE_AGE("Particles.Age", 0),
    PARTICLE_SPEED("Particles.Speed", 0),
    PARTICLE_RANDOM("Particles.Random", 0),
    EMITTER_AGE("Emitter.Age", 0),
    EMITTER_NORMALIZED_AGE("Emitter.NormalizedAge", 0),
    SYSTEM_AGE("System.Age", 0),
    SYSTEM_SPEED("System.Speed", 0);

    private final String id;
    private final int userSlot;

    VfxNamespace(String id, int userSlot)
    {
        this.id = id;
        this.userSlot = userSlot;
    }

    public String getId()
    {
        return this.id;
    }

    public int getUserSlot()
    {
        return this.userSlot;
    }

    public boolean isUserParam()
    {
        return this.userSlot >= 1 && this.userSlot <= 6;
    }

    public static VfxNamespace fromId(String id)
    {
        if (id != null)
        {
            for (VfxNamespace ns : values())
            {
                if (ns.id.equalsIgnoreCase(id) || ns.name().equalsIgnoreCase(id))
                {
                    return ns;
                }
            }
        }

        return USER_1;
    }
}
