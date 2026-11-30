package mchorse.bbs_mod.physics.collision;

public enum CollisionThickness
{
    OUTWARD("outward"),

    INWARD("inward"),

    CENTERED("centered");

    public final String id;

    CollisionThickness(String id)
    {
        this.id = id;
    }

    public static CollisionThickness byId(String id, CollisionThickness fallback)
    {
        for (CollisionThickness value : values())
        {
            if (value.id.equals(id))
            {
                return value;
            }
        }

        return fallback;
    }
}
