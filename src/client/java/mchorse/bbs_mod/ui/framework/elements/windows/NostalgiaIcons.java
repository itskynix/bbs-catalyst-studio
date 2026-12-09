package mchorse.bbs_mod.ui.framework.elements.windows;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.resources.Pixels;

import java.util.IdentityHashMap;
import java.util.Map;

public final class NostalgiaIcons
{
    public static final Link ATLAS = Link.assets("textures/icons_nostalji.png");

    private static final Map<Icon, Boolean> CACHE = new IdentityHashMap<>();

    private static boolean[] filled;
    private static int width;
    private static int height;
    private static boolean loaded;

    private NostalgiaIcons()
    {}

    public static boolean has(Icon icon)
    {
        if (icon.w <= 0 || icon.h <= 0 || !Icons.ATLAS.equals(icon.texture))
        {
            return false;
        }

        if (!loaded)
        {
            load();
        }

        if (filled == null)
        {
            return false;
        }

        Boolean cached = CACHE.get(icon);

        if (cached == null)
        {
            cached = scan(icon);
            CACHE.put(icon, cached);
        }

        return cached;
    }

    private static boolean scan(Icon icon)
    {
        if (icon.x < 0 || icon.y < 0 || icon.x + icon.w > width || icon.y + icon.h > height)
        {
            return false;
        }

        for (int y = icon.y; y < icon.y + icon.h; y++)
        {
            for (int x = icon.x; x < icon.x + icon.w; x++)
            {
                if (filled[y * width + x])
                {
                    return true;
                }
            }
        }

        return false;
    }

    private static void load()
    {
        loaded = true;

        try
        {
            Pixels pixels = BBSModClient.getTextures().getPixels(ATLAS);
            int[] argb = pixels.getARGB();

            width = pixels.width;
            height = pixels.height;
            filled = new boolean[width * height];

            for (int i = 0; i < filled.length; i++)
            {
                filled[i] = (argb[i] >>> 24) > 40;
            }

            pixels.delete();
        }
        catch (Throwable e)
        {
            filled = null;
        }
    }
}
