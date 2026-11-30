package mchorse.bbs_mod.film.replays.tracks;

public enum TrackKind
{
    PROPERTY("property"),

    BONE("bone"),

    BONE_CONSTRAINT("bone_constraint"),

    MATERIAL_TEXTURE("material_texture"),

    MATERIAL_PROP("material_prop"),

    IK_TARGET("ik_target"),

    POLE_TARGET("pole_target"),

    PHYSICS_TARGET("physics_target"),

    IK_CONTROLS("ik_controls"),

    PHYSICS_CONTROLS("physics_controls"),

    WIND_CONTROLS("wind_controls");

    public final String key;

    private TrackKind(String key)
    {
        this.key = key;
    }

    public static TrackKind byKey(String key)
    {
        for (TrackKind kind : values())
        {
            if (kind.key.equals(key))
            {
                return kind;
            }
        }

        return null;
    }

    public boolean isSolver()
    {
        return this != PROPERTY && this != BONE && this != BONE_CONSTRAINT
            && this != MATERIAL_TEXTURE && this != MATERIAL_PROP;
    }

    public boolean isWholeForm()
    {
        return this == IK_CONTROLS || this == PHYSICS_CONTROLS || this == WIND_CONTROLS;
    }
}
