package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSSettings;
import net.minecraft.client.gl.ShaderProgram;

public class PixelArt
{
    private static boolean drawingUI;

    public static boolean isEnabled()
    {
        return BBSSettings.pixelArtSmoothing.get();
    }

    public static void setDrawingUI(boolean drawing)
    {
        drawingUI = drawing;
    }

    public static ShaderProgram getTextProgram(boolean intensity)
    {
        if (!drawingUI || !isEnabled())
        {
            return null;
        }

        return intensity ? BBSShaders.getPixelArtTextIntensityProgram() : BBSShaders.getPixelArtTextProgram();
    }
}
