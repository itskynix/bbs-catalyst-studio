package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.physics.collision.CollisionMode;

public final class PhysicsColors
{
    private PhysicsColors()
    {}

    public static int markup(CollisionMode mode)
    {
        return switch (mode)
        {
            case AUTO -> Colors.CYAN;
            case PIXELS -> Colors.GREEN;
            default -> Colors.ORANGE;
        };
    }
}
