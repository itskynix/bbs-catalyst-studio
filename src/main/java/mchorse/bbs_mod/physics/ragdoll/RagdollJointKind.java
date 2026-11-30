package mchorse.bbs_mod.physics.ragdoll;

public enum RagdollJointKind
{
    CONE("cone"),

    HINGE("hinge"),

    FIXED("fixed"),

    FREE("free");

    public final String id;

    RagdollJointKind(String id)
    {
        this.id = id;
    }

    public static RagdollJointKind byId(String id, RagdollJointKind fallback)
    {
        for (RagdollJointKind kind : values())
        {
            if (kind.id.equals(id))
            {
                return kind;
            }
        }

        return fallback;
    }
}
