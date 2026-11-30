package mchorse.bbs_mod.forms.renderers.utils;

public final class FakeSpaceSky
{
    private static final long HOLD_NANOS = 300_000_000L;

    private static long lastDrawn;
    private static float red;
    private static float green;
    private static float blue;

    private FakeSpaceSky()
    {}

    public static void drawn(float r, float g, float b)
    {
        lastDrawn = System.nanoTime();
        red = r;
        green = g;
        blue = b;
    }

    public static boolean isActive()
    {
        return lastDrawn != 0L && System.nanoTime() - lastDrawn < HOLD_NANOS;
    }

    public static float red()
    {
        return red;
    }

    public static float green()
    {
        return green;
    }

    public static float blue()
    {
        return blue;
    }
}
