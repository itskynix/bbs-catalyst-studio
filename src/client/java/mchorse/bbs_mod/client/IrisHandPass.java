package mchorse.bbs_mod.client;

import mchorse.bbs_mod.utils.iris.IrisUtils;
import net.fabricmc.loader.api.FabricLoader;

public class IrisHandPass
{
    private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

    private static boolean solid;
    private static boolean translucent;
    private static boolean drawn;
    private static boolean drawing;

    public static boolean isShaderPackInUse()
    {
        return IRIS && IrisUtils.isShaderPackEnabled();
    }

    public static boolean isActive()
    {
        return (solid || translucent) && !drawing;
    }

    public static boolean isPass()
    {
        return solid || translucent;
    }

    public static void setDrawing(boolean value)
    {
        drawing = value;
    }

    public static boolean isTranslucent()
    {
        return translucent;
    }

    public static void markDrawn()
    {
        drawn = true;
    }

    public static boolean consumeDrawn()
    {
        boolean result = drawn;

        drawn = false;

        return result;
    }

    public static void begin(boolean translucentPass)
    {
        solid = !translucentPass;
        translucent = translucentPass;
    }

    public static void end()
    {
        solid = false;
        translucent = false;
    }
}
