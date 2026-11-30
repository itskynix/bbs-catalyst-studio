package mchorse.bbs_mod.physics.client.collision;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.graphics.texture.TextureManager;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.resources.Pixels;
import mchorse.bbs_mod.physics.BBSPhysics;

import java.nio.ByteBuffer;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;

public final class TextureAlpha
{
    private static final int OPAQUE = 128;

    private static final int CACHE_LIMIT = 64;

    private static final Map<Link, TextureAlpha> CACHE = new HashMap<>();

    public final int width;
    public final int height;

    private final BitSet painted;

    private final Texture source;

    private TextureAlpha(int width, int height, BitSet painted, Texture source)
    {
        this.width = width;
        this.height = height;
        this.painted = painted;
        this.source = source;
    }

    public static TextureAlpha of(Link link)
    {
        if (link == null)
        {
            return null;
        }

        TextureManager manager = BBSModClient.getTextures();
        Texture current = manager.textures.get(link);
        TextureAlpha cached = CACHE.get(link);

        if (cached != null && (current == null || cached.source == current))
        {
            return cached;
        }

        TextureAlpha fresh = read(manager, link);

        if (fresh == null)
        {
            return null;
        }

        if (CACHE.size() >= CACHE_LIMIT)
        {
            CACHE.clear();
        }

        CACHE.put(link, fresh);

        return fresh;
    }

    public static TextureAlpha of(int width, int height, BitSet painted)
    {
        return new TextureAlpha(width, height, painted, null);
    }

    public boolean isPainted(int x, int y)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return false;
        }

        return this.painted.get(x + y * this.width);
    }

    private static TextureAlpha read(TextureManager manager, Link link)
    {
        Texture texture = manager.getTexture(link, org.lwjgl.opengl.GL11.GL_NEAREST, true);

        if (texture == null || texture == manager.getError() || !texture.isValid())
        {
            return null;
        }

        Pixels pixels = null;

        try
        {
            pixels = RenderSystem.isOnRenderThread() ? Texture.pixelsFromTexture(texture) : manager.getPixels(link);

            if (pixels == null || pixels.getBuffer() == null)
            {
                return null;
            }

            return scan(pixels, texture);
        }
        catch (Exception e)
        {
            BBSPhysics.LOGGER.warn("Could not read the pixels of '{}' for collision; its cubes collide by their whole sides.", link, e);

            return null;
        }
        finally
        {
            if (pixels != null && pixels.getBuffer() != null)
            {
                pixels.delete();
            }
        }
    }

    private static TextureAlpha scan(Pixels pixels, Texture source)
    {
        int width = pixels.width;
        int height = pixels.height;
        int bits = pixels.bits;
        ByteBuffer buffer = pixels.getBuffer();
        BitSet painted = new BitSet(width * height);

        if (bits < 4)
        {
            painted.set(0, width * height);

            return new TextureAlpha(width, height, painted, source);
        }

        int count = Math.min(width * height, buffer.capacity() / bits);

        for (int i = 0; i < count; i++)
        {
            if ((buffer.get(i * bits + 3) & 0xff) >= OPAQUE)
            {
                painted.set(i);
            }
        }

        return new TextureAlpha(width, height, painted, source);
    }
}
