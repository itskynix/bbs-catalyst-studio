package mchorse.bbs_mod.forms.renderers.utils;

public final class FormIllusions
{
    private static int drawing;

    private FormIllusions()
    {}

    public static void begin()
    {
        drawing += 1;
    }

    public static void end()
    {
        drawing = Math.max(0, drawing - 1);
    }

    public static boolean isDrawing()
    {
        return drawing > 0;
    }

    public static float noise(int copy, int axis, long moment)
    {
        long n = copy * 374761393L + axis * 668265263L + moment * 2246822519L;

        n = (n ^ (n >>> 13)) * 1274126177L;
        n ^= n >>> 16;

        return ((n & 0xFFFFL) / (float) 0xFFFF) * 2F - 1F;
    }
}
