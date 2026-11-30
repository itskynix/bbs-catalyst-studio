package mchorse.bbs_mod.recap;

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
