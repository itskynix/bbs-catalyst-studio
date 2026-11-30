package mchorse.bbs_mod.physics.cloth;

public enum ClothEdge
{
    TOP,

    LEFT,

    TOP_CORNERS,

    NONE;

    public static ClothEdge of(String name)
    {
        for (ClothEdge edge : values())
        {
            if (edge.name().equalsIgnoreCase(name))
            {
                return edge;
            }
        }

        return TOP;
    }

    public boolean holds(int c, int r, int w, int h)
    {
        return switch (this)
        {
            case TOP -> r == 0;
            case LEFT -> c == 0;
            case TOP_CORNERS -> r == 0 && (c == 0 || c == w - 1);
            case NONE -> false;
        };
    }
}
