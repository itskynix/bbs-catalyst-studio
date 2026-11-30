package mchorse.bbs_mod.recap;

/**
 * Whether the client is in the middle of putting a new world in place under Recap Studio, which is
 * to stay on screen through it: the game's own loading screens are held back then, and the studio
 * draws nothing while there is no complete world to draw.
 */
public final class RecapTravel
{
    private static boolean switching;

    private RecapTravel()
    {}

    public static boolean isSwitching()
    {
        return switching;
    }

    public static void setSwitching(boolean value)
    {
        switching = value;
    }
}
