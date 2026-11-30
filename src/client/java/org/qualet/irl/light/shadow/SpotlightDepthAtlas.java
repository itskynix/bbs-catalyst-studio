package org.qualet.irl.light.shadow;

public final class SpotlightDepthAtlas
{
    private static final int[] TIER_CELLS = { 8, 6, 2 };

    private static final DepthTileAtlas INSTANCE =
        new DepthTileAtlas("spot", 4, 4, 1, 1, TIER_CELLS, 1024);

    static
    {
        if (INSTANCE.tileCount() > 64)
        {
            throw new IllegalStateException("SpotlightDepthAtlas: tileCount " + INSTANCE.tileCount() + " > 64 (downstream dirty masks are long)");
        }
    }

    private SpotlightDepthAtlas()
    {}

    private static int evsmShift = 1;

    public static int getTileSize()
    {
        return INSTANCE.getTileSize();
    }

    public static int evsmShift()
    {
        return evsmShift;
    }

    public static void setEvsmShift(int shift)
    {
        int s = Math.max(1, Math.min(2, shift));
        if (s == evsmShift)
        {
            return;
        }
        SpotShadowEvsm.delete();
        evsmShift = s;
    }

    public static int getAtlasWidth()
    {
        return INSTANCE.getAtlasWidth();
    }

    public static int getAtlasHeight()
    {
        return INSTANCE.getAtlasHeight();
    }

    public static int getGlTextureId()
    {
        return INSTANCE.getGlTextureId();
    }

    public static int getFboId(boolean staticLayer)
    {
        return INSTANCE.getFboId(staticLayer);
    }

    public static int tileCount()
    {
        return INSTANCE.tileCount();
    }

    public static int tierStartTile(int t)
    {
        return INSTANCE.tierStartTile(t);
    }

    public static int tierTileCount(int t)
    {
        return INSTANCE.tierTileCount(t);
    }

    public static int tilePixelX(int tile)
    {
        return INSTANCE.tilePixelX(tile);
    }

    public static int tilePixelY(int tile)
    {
        return INSTANCE.tilePixelY(tile);
    }

    public static int tileSizePx(int tile)
    {
        return INSTANCE.unitSizePx(tile);
    }

    public static int tileTier(int tile)
    {
        return INSTANCE.tileTier(tile);
    }

    public static void copyStaticToLive(int tile)
    {
        INSTANCE.copyStaticToLive(tile);
    }

    public static void copyStaticToLiveRect(int tile, int localX, int localY, int w, int h)
    {
        INSTANCE.copyStaticToLiveRect(INSTANCE.tilePixelX(tile) + localX, INSTANCE.tilePixelY(tile) + localY, w, h);
    }

    public static void delete()
    {
        SpotShadowPyramid.delete();
        SpotShadowEvsm.delete();
        INSTANCE.delete();
    }

    public static void setTileSize(int newSize)
    {
        int maxTex = org.lwjgl.opengl.GL11.glGetInteger(org.lwjgl.opengl.GL11.GL_MAX_TEXTURE_SIZE);
        int size = newSize;
        while (size > 256 && size * 4 > maxTex)
        {
            size >>= 1;
        }
        if (size != newSize)
        {
            System.err.println("[irl-core] SpotlightDepthAtlas: tile size " + newSize
                + " needs a " + (newSize * 4) + "px atlas > GL_MAX_TEXTURE_SIZE "
                + maxTex + "; clamped to " + size);
        }
        long resident = INSTANCE.allocatedBytes()
            + SpotShadowPyramid.allocatedBytes() + SpotShadowEvsm.allocatedBytes();
        long budget = ShadowVramBudget.chainBudgetBytes(resident);
        long cap = budget >= 0 ? budget : ShadowVramBudget.FALLBACK_CHAIN_BYTES;
        int preBudget = size;
        while (size > 256 && ShadowVramBudget.spotFullFootprintBytes(size, evsmShift) > cap)
        {
            size >>= 1;
        }
        if (size != preBudget)
        {
            System.out.println("[irl-core] SpotlightDepthAtlas: tile size " + preBudget
                + " needs " + (ShadowVramBudget.spotFullFootprintBytes(preBudget, evsmShift) >> 20)
                + " MiB > chain budget " + (cap >> 20) + " MiB"
                + (budget < 0 ? " (free VRAM unqueryable, fallback cap)" : "")
                + "; clamped to " + size);
        }
        if (size == INSTANCE.getTileSize())
        {
            return;
        }
        delete();
        INSTANCE.setTileSize(size);
    }
}
