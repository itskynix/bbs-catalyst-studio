package mchorse.bbs_mod.graphics.window;

import mchorse.bbs_mod.utils.resources.Pixels;

public class ImageClipboard
{
    private static Pixels stored;
    private static boolean hasOrigin;
    private static int originX;
    private static int originY;

    public static void copy(Pixels pixels)
    {
        store(pixels, false, 0, 0);
    }

    public static void copy(Pixels pixels, int originX, int originY)
    {
        store(pixels, true, originX, originY);
    }

    private static void store(Pixels pixels, boolean withOrigin, int x, int y)
    {
        if (pixels == null)
        {
            return;
        }

        Pixels copy = pixels.createCopy(0, 0, pixels.width, pixels.height);

        if (stored != null)
        {
            stored.delete();
        }

        stored = copy;
        hasOrigin = withOrigin;
        originX = x;
        originY = y;
    }

    public static Pixels paste()
    {
        if (stored == null)
        {
            return null;
        }

        return stored.createCopy(0, 0, stored.width, stored.height);
    }

    public static boolean hasOrigin()
    {
        return stored != null && hasOrigin;
    }

    public static int getOriginX()
    {
        return originX;
    }

    public static int getOriginY()
    {
        return originY;
    }

    public static boolean hasImage()
    {
        return stored != null;
    }
}
