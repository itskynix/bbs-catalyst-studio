package mchorse.bbs_mod.physics.collision;

public enum CollisionMode
{
    NONE("none"),

    AUTO("auto"),

    PIXELS("pixels"),

    SHAPES("shapes");

    public final String id;

    CollisionMode(String id)
    {
        this.id = id;
    }

    public static CollisionMode byId(String id, CollisionMode fallback)
    {
        if ("face".equals(id))
        {
            return PIXELS;
        }

        for (CollisionMode mode : values())
        {
            if (mode.id.equals(id))
            {
                return mode;
            }
        }

        return fallback;
    }
}
