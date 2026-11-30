package mchorse.bbs_mod.physics.collision;

import org.joml.Vector3f;

public record CollisionShape(CollisionKind kind, Vector3f offset, Vector3f rotation, Vector3f size)
{
    public CollisionShape
    {
        kind = kind == null ? CollisionKind.BOX : kind;
        offset = offset == null ? new Vector3f() : offset;
        rotation = rotation == null ? new Vector3f() : rotation;
        size = size == null ? new Vector3f(0.5F) : size;
    }

    public static CollisionShape of(CollisionKind kind, float size)
    {
        return new CollisionShape(kind, new Vector3f(), new Vector3f(), new Vector3f(size));
    }

    public CollisionShape copy()
    {
        return new CollisionShape(this.kind, new Vector3f(this.offset), new Vector3f(this.rotation), new Vector3f(this.size));
    }
}
