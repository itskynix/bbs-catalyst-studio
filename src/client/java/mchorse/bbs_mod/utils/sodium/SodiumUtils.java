package mchorse.bbs_mod.utils.sodium;

//? if >=1.21 {
import net.caffeinemc.mods.sodium.client.SodiumClientMod;
//?} else {
/*import me.jellysquid.mods.sodium.client.SodiumClientMod;
*///?}
//? if >=1.21 {
import net.caffeinemc.mods.sodium.client.gui.SodiumGameOptions;
//?} else {
/*import me.jellysquid.mods.sodium.client.gui.SodiumGameOptions;
*///?}
import mchorse.bbs_mod.forms.renderers.utils.RecolorVertexSodiumConsumer;
import mchorse.bbs_mod.utils.colors.Color;
import net.minecraft.client.render.VertexConsumer;

public class SodiumUtils
{
    private static boolean savedBlockFaceCulling;
    private static boolean savedFogOcclusion;

    public static VertexConsumer createVertexBuffer(VertexConsumer b, Color color)
    {
        return new RecolorVertexSodiumConsumer(b, color);
    }

    public static void disablePointCameraCulling()
    {
        SodiumGameOptions.PerformanceSettings performance = SodiumClientMod.options().performance;

        savedBlockFaceCulling = performance.useBlockFaceCulling;
        savedFogOcclusion = performance.useFogOcclusion;

        performance.useBlockFaceCulling = false;
        performance.useFogOcclusion = false;
    }

    public static void restorePointCameraCulling()
    {
        SodiumGameOptions.PerformanceSettings performance = SodiumClientMod.options().performance;

        performance.useBlockFaceCulling = savedBlockFaceCulling;
        performance.useFogOcclusion = savedFogOcclusion;
    }
}