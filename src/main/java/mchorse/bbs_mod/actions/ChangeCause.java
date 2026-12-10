package mchorse.bbs_mod.actions;

import java.util.UUID;

public class ChangeCause
{
    private static final ThreadLocal<UUID> CURRENT = new ThreadLocal<>();

    public static UUID get()
    {
        return CURRENT.get();
    }

    public static UUID enter(UUID player)
    {
        UUID previous = CURRENT.get();

        CURRENT.set(player);

        return previous;
    }

    public static void leave(UUID previous)
    {
        if (previous == null)
        {
            CURRENT.remove();
        }
        else
        {
            CURRENT.set(previous);
        }
    }
}
