package org.qualet.irl.light.shadow;

import org.lwjgl.opengl.GL11;

public final class PointDepthAtlas
{
    private static final int[] TIER_SUPERCELLS = { 2, 3, 1 };
    private static final int GRID_X = 2;
    private static final int GRID_Y = 3;

    public static final int[] FACE_COL = { 0, 1, 2, 0, 1, 2 };
    public static final int[] FACE_ROW = { 0, 0, 0, 1, 1, 1 };

    private static final DepthTileAtlas INSTANCE =
        new DepthTileAtlas("point", GRID_X, GRID_Y, 3, 2, TIER_SUPERCELLS, 1024);

    static
    {
        if (INSTANCE.tileCount() > 64)
        {
            throw new IllegalStateException("PointDepthAtlas: blockCount " + INSTANCE.tileCount() + " > 64 (downstream dirty masks are long)");
        }
    }

    private PointDepthAtlas()
    {}

    public static int getTileSize()
    {
        return INSTANCE.getTileSize();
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

    public static int blockCount()
    {
        return INSTANCE.tileCount();
    }

    public static int tierStartBlock(int t)
    {
        return INSTANCE.tierStartTile(t);
    }

    public static int tierBlockCount(int t)
    {
        return INSTANCE.tierTileCount(t);
    }

    public static int blockTier(int block)
    {
        return INSTANCE.tileTier(block);
    }

    public static int tierFaceSizePx(int t)
    {
        return INSTANCE.getTileSize() >> t;
    }

    public static int blockPixelX(int block)
    {
        return INSTANCE.tilePixelX(block);
    }

    public static int blockPixelY(int block)
    {
        return INSTANCE.tilePixelY(block);
    }

    public static int faceSizePx(int block)
    {
        return INSTANCE.unitSizePx(block);
    }

    public static int facePixelX(int block, int face)
    {
        return INSTANCE.tilePixelX(block) + FACE_COL[face] * INSTANCE.unitSizePx(block);
    }

    public static int facePixelY(int block, int face)
    {
        return INSTANCE.tilePixelY(block) + FACE_ROW[face] * INSTANCE.unitSizePx(block);
    }

    public static void copyStaticToLive(int block)
    {
        INSTANCE.copyStaticToLive(block);
    }

    public static void copyStaticFaceToLive(int block, int face)
    {
        int f = INSTANCE.unitSizePx(block);
        INSTANCE.copyStaticToLiveRect(facePixelX(block, face), facePixelY(block, face), f, f);
    }

    public static void delete()
    {
        PointShadowPyramid.delete();
        PointShadowEvsm.delete();
        INSTANCE.delete();
    }

    public static void setTileSize(int newSize)
    {
        int maxTex = GL11.glGetInteger(GL11.GL_MAX_TEXTURE_SIZE);
        int size = newSize;
        while (size > 256 && size * (GRID_X * 3) > maxTex)
        {
            size >>= 1;
        }
        if (size != newSize)
        {
            System.err.println("[irl-core] PointDepthAtlas: face size " + newSize
                + " needs a " + (newSize * GRID_X * 3) + "px atlas > GL_MAX_TEXTURE_SIZE "
                + maxTex + "; clamped to " + size);
        }
        long resident = INSTANCE.allocatedBytes()
            + PointShadowPyramid.allocatedBytes() + PointShadowEvsm.allocatedBytes();
        long budget = ShadowVramBudget.chainBudgetBytes(resident);
        long cap = budget >= 0 ? budget : ShadowVramBudget.FALLBACK_CHAIN_BYTES;
        int preBudget = size;
        while (size > 256 && ShadowVramBudget.pointMinFootprintBytes(size) > cap)
        {
            size >>= 1;
        }
        if (size != preBudget)
        {
            System.out.println("[irl-core] PointDepthAtlas: face size " + preBudget
                + " needs " + (ShadowVramBudget.pointMinFootprintBytes(preBudget) >> 20)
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
