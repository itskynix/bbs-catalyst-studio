package mchorse.bbs_mod.physics.collision;

public enum CollisionKind
{
    BOX("box"),

    SPHERE("sphere"),

    CAPSULE("capsule"),

    CYLINDER("cylinder");

    public final String id;

    CollisionKind(String id)
    {
        this.id = id;
    }

    public static CollisionKind byId(String id, CollisionKind fallback)
    {
        for (CollisionKind kind : values())
        {
            if (kind.id.equals(id))
            {
                return kind;
            }
        }

        return fallback;
    }
}
