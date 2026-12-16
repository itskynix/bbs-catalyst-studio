package mchorse.bbs_mod.ui.framework.elements.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

public final class ViewportBackdrop
{
    public static final String NONE = "none";
    public static final String GALAXY = "galaxy";
    public static final String DAYLIGHT = "daylight";
    public static final String AURORA = "aurora";
    public static final String CUSTOM = "custom";

    private static final String CUSTOM_PREFIX = CUSTOM + ":";
    private static final int WIDTH = 768;
    private static final int HEIGHT = 432;

    private static final Map<String, Texture> PRESETS = new HashMap<>();

    private ViewportBackdrop()
    {}

    public static String mode()
    {
        String value = BBSSettings.viewportBackdrop.get();

        if (value.startsWith(CUSTOM_PREFIX))
        {
            return CUSTOM;
        }

        return value.equals(GALAXY) || value.equals(DAYLIGHT) || value.equals(AURORA) ? value : NONE;
    }

    public static String customPath()
    {
        String value = BBSSettings.viewportBackdrop.get();

        return value.startsWith(CUSTOM_PREFIX) ? value.substring(CUSTOM_PREFIX.length()) : "";
    }

    public static String custom(Link link)
    {
        return CUSTOM_PREFIX + (link == null ? "" : link.toString());
    }

    public static Texture current()
    {
        return texture(mode(), customPath());
    }

    public static Texture texture(String mode, String path)
    {
        if (mode.equals(CUSTOM))
        {
            if (path.isEmpty())
            {
                return null;
            }

            Texture texture = BBSModClient.getTextures().getTexture(Link.create(path));

            return texture == null || !texture.isValid() || texture == BBSModClient.getTextures().getError() || texture.width <= 0 ? null : texture;
        }

        if (mode.equals(NONE))
        {
            return null;
        }

        Texture texture = PRESETS.get(mode);

        if (texture == null)
        {
            texture = build(mode);
            PRESETS.put(mode, texture);
        }

        return texture;
    }

    private static Texture build(String mode)
    {
        float[] rgb = new float[WIDTH * HEIGHT * 3];

        switch (mode)
        {
            case GALAXY -> galaxy(rgb);
            case DAYLIGHT -> daylight(rgb);
            default -> aurora(rgb);
        }

        ByteBuffer buffer = MemoryUtil.memAlloc(WIDTH * HEIGHT * 4);

        try
        {
            for (int i = 0; i < WIDTH * HEIGHT; i++)
            {
                buffer.put(i * 4, (byte) byteOf(rgb[i * 3]));
                buffer.put(i * 4 + 1, (byte) byteOf(rgb[i * 3 + 1]));
                buffer.put(i * 4 + 2, (byte) byteOf(rgb[i * 3 + 2]));
                buffer.put(i * 4 + 3, (byte) 255);
            }

            Texture texture = new Texture();

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(texture.id);
            texture.setFilter(GL11.GL_LINEAR);
            texture.setWrap(GL13.GL_CLAMP_TO_EDGE);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            texture.uploadTexture(GL11.GL_TEXTURE_2D, 0, WIDTH, HEIGHT, buffer);

            return texture;
        }
        finally
        {
            MemoryUtil.memFree(buffer);
        }
    }

    private static int byteOf(float value)
    {
        float tone = value / (1F + Math.max(0F, value - 0.85F));

        return Math.max(0, Math.min(255, Math.round(tone * 255F)));
    }

    private static float hash(int x, int y, int seed)
    {
        int h = x * 374761393 + y * 668265263 + seed * 144665;

        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;

        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static float noise(float x, float y, int seed)
    {
        int ix = (int) Math.floor(x);
        int iy = (int) Math.floor(y);
        float fx = x - ix;
        float fy = y - iy;
        float sx = fx * fx * (3F - 2F * fx);
        float sy = fy * fy * (3F - 2F * fy);
        float a = hash(ix, iy, seed);
        float b = hash(ix + 1, iy, seed);
        float c = hash(ix, iy + 1, seed);
        float d = hash(ix + 1, iy + 1, seed);

        return (a + (b - a) * sx) + ((c + (d - c) * sx) - (a + (b - a) * sx)) * sy;
    }

    private static float fbm(float x, float y, int seed, int octaves)
    {
        float sum = 0F;
        float amplitude = 0.5F;
        float total = 0F;

        for (int i = 0; i < octaves; i++)
        {
            sum += noise(x, y, seed + i * 17) * amplitude;
            total += amplitude;
            x *= 2.03F;
            y *= 2.03F;
            amplitude *= 0.5F;
        }

        return sum / total;
    }

    private static void put(float[] rgb, int x, int y, float r, float g, float b)
    {
        if (x < 0 || y < 0 || x >= WIDTH || y >= HEIGHT)
        {
            return;
        }

        int i = (y * WIDTH + x) * 3;

        rgb[i] += r;
        rgb[i + 1] += g;
        rgb[i + 2] += b;
    }

    private static void stars(float[] rgb, int seed, int count, float strength, float[] tint)
    {
        for (int n = 0; n < count; n++)
        {
            int x = (int) (hash(n, 1, seed) * WIDTH);
            int y = (int) (hash(n, 2, seed) * HEIGHT);
            float size = hash(n, 3, seed);
            float glow = 0.25F + size * size * 0.75F;
            float warm = hash(n, 4, seed);
            float r = tint[0] * (0.8F + warm * 0.4F);
            float g = tint[1];
            float b = tint[2] * (1.2F - warm * 0.4F);
            int radius = size > 0.96F ? 3 : size > 0.8F ? 2 : 1;

            for (int dy = -radius; dy <= radius; dy++)
            {
                for (int dx = -radius; dx <= radius; dx++)
                {
                    float falloff = (float) Math.exp(-(dx * dx + dy * dy) / (0.6F + radius * 0.5F));

                    put(rgb, x + dx, y + dy, r * glow * falloff * strength, g * glow * falloff * strength, b * glow * falloff * strength);
                }
            }
        }
    }

    private static void galaxy(float[] rgb)
    {
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                float u = x / (float) WIDTH;
                float v = y / (float) HEIGHT;
                float band = (v - 0.5F) - (u - 0.5F) * -0.45F;
                float core = (float) Math.exp(-band * band * 14F);
                float cloud = fbm(u * 5F, v * 3F, 11, 5);
                float dust = fbm(u * 9F + 4F, v * 6F, 41, 4);
                float lane = (float) Math.exp(-Math.pow(band + 0.02F + (dust - 0.5F) * 0.1F, 2) * 400F);
                float nebula = Math.max(0F, cloud - 0.35F) * 1.8F;
                float r = 0.018F + nebula * (0.55F * core + 0.18F) + core * 0.28F * dust;
                float g = 0.012F + nebula * (0.18F * core + 0.06F) + core * 0.14F * dust;
                float b = 0.05F + nebula * (0.85F * core + 0.3F) + core * 0.4F * dust;
                float teal = Math.max(0F, fbm(u * 3F + 9F, v * 2.5F, 77, 4) - 0.55F) * 1.4F;

                g += teal * 0.35F;
                b += teal * 0.3F;
                r *= 1F - lane * 0.55F;
                g *= 1F - lane * 0.55F;
                b *= 1F - lane * 0.4F;

                float vignette = 1F - 0.55F * ((u - 0.5F) * (u - 0.5F) + (v - 0.5F) * (v - 0.5F)) * 2F;

                int i = (y * WIDTH + x) * 3;

                rgb[i] = r * vignette;
                rgb[i + 1] = g * vignette;
                rgb[i + 2] = b * vignette;
            }
        }

        stars(rgb, 3, 900, 0.9F, new float[] {1F, 1F, 1F});
        stars(rgb, 9, 70, 1.4F, new float[] {1F, 0.95F, 0.9F});
    }

    private static void daylight(float[] rgb)
    {
        float sunX = 0.74F;
        float sunY = 0.26F;

        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                float u = x / (float) WIDTH;
                float v = y / (float) HEIGHT;
                float t = (float) Math.pow(v, 0.8F);
                float r = 0.2F + (0.72F - 0.2F) * t;
                float g = 0.46F + (0.86F - 0.46F) * t;
                float b = 0.9F + (1F - 0.9F) * t;
                float dx = (u - sunX) * (WIDTH / (float) HEIGHT);
                float dy = v - sunY;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);
                float glow = (float) Math.exp(-distance * distance * 26F);
                float disc = (float) Math.exp(-Math.pow(Math.max(0F, distance - 0.035F) * 90F, 2));
                float cloud = fbm(u * 4.2F + 2F, v * 7F, 5, 5);
                float body = Math.max(0F, Math.min(1F, (cloud - (0.5F + v * 0.1F)) * 4F));
                float shade = 0.88F + 0.12F * fbm(u * 8F, v * 14F + 3F, 23, 3);
                float lit = Math.min(1F, glow * 1.4F);

                r += glow * 0.55F + disc * 0.9F;
                g += glow * 0.45F + disc * 0.85F;
                b += glow * 0.2F + disc * 0.7F;

                r += (shade * (1F + lit * 0.1F) - r) * body * 0.82F;
                g += (shade * (1F + lit * 0.05F) - g) * body * 0.82F;
                b += (shade * 1F - b) * body * 0.82F;

                int i = (y * WIDTH + x) * 3;

                rgb[i] = r;
                rgb[i + 1] = g;
                rgb[i + 2] = b;
            }
        }
    }

    private static void aurora(float[] rgb)
    {
        for (int y = 0; y < HEIGHT; y++)
        {
            for (int x = 0; x < WIDTH; x++)
            {
                float u = x / (float) WIDTH;
                float v = y / (float) HEIGHT;
                float r = 0.02F + 0.05F * v;
                float g = 0.04F + 0.09F * v;
                float b = 0.10F + 0.18F * v;

                for (int ribbon = 0; ribbon < 3; ribbon++)
                {
                    float centre = 0.32F + ribbon * 0.12F + 0.09F * (float) Math.sin(u * (3F + ribbon) * 2.2F + ribbon * 1.7F) + 0.06F * (fbm(u * 3F, ribbon * 5F, 31 + ribbon, 3) - 0.5F);
                    float height = v - centre;
                    float curtain = fbm(u * 24F + ribbon * 7F, v * 0.8F, 91 + ribbon, 3);
                    float body = (float) Math.exp(-Math.pow(height * (height > 0F ? 5.5F : 14F), 2)) * (0.45F + curtain * 0.9F);
                    float mix = Math.max(0F, Math.min(1F, (-height + 0.25F) / 0.5F));
                    float cr = 0.35F + (0.95F - 0.35F) * mix;
                    float cg = 1F + (0.55F - 1F) * mix;
                    float cb = 0.75F + (1F - 0.75F) * mix;
                    float strength = body * (0.55F - ribbon * 0.1F);

                    r += cr * strength * 0.7F;
                    g += cg * strength * 0.8F;
                    b += cb * strength * 0.85F;
                }

                float horizon = (float) Math.exp(-Math.pow((v - 1.02F) * 4F, 2)) * 0.12F;

                int i = (y * WIDTH + x) * 3;

                rgb[i] = r + horizon * 0.8F;
                rgb[i + 1] = g + horizon * 0.5F;
                rgb[i + 2] = b + horizon * 0.9F;
            }
        }

        stars(rgb, 21, 420, 0.7F, new float[] {0.9F, 0.95F, 1F});
    }
}
