package org.qualet.irl.light;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

public final class BlueNoiseTexture
{
    public static final int RES = 128;

    private static final String RESOURCE = "/assets/irl-core/blue_noise_128.raw";

    private static int texId = 0;
    private static boolean attempted = false;

    private BlueNoiseTexture()
    {
    }

    public static int getId()
    {
        if (!attempted)
        {
            attempted = true;
            create();
        }
        return texId;
    }

    private static void create()
    {
        byte[] raw = readResource();
        if (raw == null)
        {
            return;
        }

        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevPbo = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING);
        int prevAlign = GL11.glGetInteger(GL11.GL_UNPACK_ALIGNMENT);
        int prevRowLen = GL11.glGetInteger(GL11.GL_UNPACK_ROW_LENGTH);
        int prevSkipRows = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_ROWS);
        int prevSkipPixels = GL11.glGetInteger(GL11.GL_UNPACK_SKIP_PIXELS);

        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, 0);

        ByteBuffer pixels = MemoryUtil.memAlloc(raw.length);
        try
        {
            pixels.put(raw).flip();

            texId = GlStateManager._genTexture();
            GlStateManager._bindTexture(texId);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, RES, RES, 0,
                GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, pixels);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        }
        finally
        {
            MemoryUtil.memFree(pixels);
        }

        GlStateManager._bindTexture(prevTex);
        GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, prevPbo);
        GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, prevAlign);
        GL11.glPixelStorei(GL11.GL_UNPACK_ROW_LENGTH, prevRowLen);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_ROWS, prevSkipRows);
        GL11.glPixelStorei(GL11.GL_UNPACK_SKIP_PIXELS, prevSkipPixels);
    }

    private static byte[] readResource()
    {
        try (InputStream in = BlueNoiseTexture.class.getResourceAsStream(RESOURCE))
        {
            if (in == null)
            {
                System.err.println("[irl-core] BlueNoiseTexture: bundled resource missing: " + RESOURCE);
                return null;
            }
            byte[] raw = in.readAllBytes();
            if (raw.length != RES * RES)
            {
                System.err.println("[irl-core] BlueNoiseTexture: bad resource size " + raw.length
                    + " (expected " + (RES * RES) + "): " + RESOURCE);
                return null;
            }
            return raw;
        }
        catch (IOException e)
        {
            System.err.println("[irl-core] BlueNoiseTexture: could not read " + RESOURCE + ": " + e);
            return null;
        }
    }

    public static void delete()
    {
        if (texId != 0)
        {
            GlStateManager._deleteTexture(texId);
            texId = 0;
        }
        attempted = false;
    }
}
