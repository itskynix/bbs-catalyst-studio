package mchorse.bbs_mod.utils;

import java.util.UUID;

public final class PlayerColor
{
    private PlayerColor()
    {}

    public static int locatorBar(UUID player)
    {
        int color = 0xFF000000 | player.hashCode();
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int max = Math.max(Math.max(r, g), b);
        int min = Math.min(Math.min(r, g), b);
        float delta = max - min;
        float saturation = max == 0 ? 0F : delta / max;
        float hue;

        if (saturation == 0F)
        {
            hue = 0F;
        }
        else
        {
            float red = (max - r) / delta;
            float green = (max - g) / delta;
            float blue = (max - b) / delta;

            if (r == max)
            {
                hue = blue - green;
            }
            else if (g == max)
            {
                hue = 2F + red - blue;
            }
            else
            {
                hue = 4F + green - red;
            }

            hue /= 6F;

            if (hue < 0F)
            {
                hue += 1F;
            }
        }

        return fromHsb(hue, saturation, 0.9F);
    }

    private static int fromHsb(float hue, float saturation, float brightness)
    {
        if (saturation == 0F)
        {
            int value = (int) (brightness * 255F + 0.5F);

            return value << 16 | value << 8 | value;
        }

        float h = (hue - (float) Math.floor(hue)) * 6F;
        float f = h - (float) Math.floor(h);
        float p = brightness * (1F - saturation);
        float q = brightness * (1F - saturation * f);
        float t = brightness * (1F - saturation * (1F - f));
        float r;
        float g;
        float b;

        switch ((int) h)
        {
            case 0 -> { r = brightness; g = t; b = p; }
            case 1 -> { r = q; g = brightness; b = p; }
            case 2 -> { r = p; g = brightness; b = t; }
            case 3 -> { r = p; g = q; b = brightness; }
            case 4 -> { r = t; g = p; b = brightness; }
            default -> { r = brightness; g = p; b = q; }
        }

        return ((int) (r * 255F + 0.5F)) << 16 | ((int) (g * 255F + 0.5F)) << 8 | (int) (b * 255F + 0.5F);
    }
}
