package org.qualet.irl.light.shadow;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL43;

import java.nio.ByteBuffer;

final class DepthTileAtlas
{
    private final String debugName;
    private final int gridX;
    private final int gridY;
    private final int cellAspectX;
    private final int cellAspectY;
    private int tileSize;

    private final int tileCount;
    private final int[] tierFirstTile = new int[4];
    private final int[] tileCellX;
    private final int[] tileCellY;
    private final int[] tileSubX;
    private final int[] tileSubY;
    private final int[] tileSizeDiv;

    private int glTextureId = 0;
    private int glFboId = 0;
    private boolean initialized = false;

    private int staticTextureId = 0;
    private int staticFboId = 0;
    private boolean staticInitialized = false;

    DepthTileAtlas(String debugName, int gridX, int gridY,
                   int cellAspectX, int cellAspectY,
                   int[] tierCells, int initialTileSize)
    {
        this.debugName = debugName;
        this.gridX = gridX;
        this.gridY = gridY;
        this.cellAspectX = cellAspectX;
        this.cellAspectY = cellAspectY;
        this.tileSize = initialTileSize;

        if (tierCells.length != 3)
        {
            throw new IllegalStateException("DepthTileAtlas(" + debugName + "): tierCells must have exactly 3 tiers, got " + tierCells.length);
        }
        int cells = tierCells[0] + tierCells[1] + tierCells[2];
        if (cells != gridX * gridY)
        {
            throw new IllegalStateException("DepthTileAtlas(" + debugName + "): tierCells sum " + cells + " != grid cells " + (gridX * gridY));
        }
        int count = tierCells[0] + tierCells[1] * 4 + tierCells[2] * 16;
        this.tileCount = count;
        this.tileCellX = new int[count];
        this.tileCellY = new int[count];
        this.tileSubX = new int[count];
        this.tileSubY = new int[count];
        this.tileSizeDiv = new int[count];

        int tile = 0;
        int cell = 0;
        for (int tier = 0; tier < 3; tier++)
        {
            this.tierFirstTile[tier] = tile;
            int div = 1 << tier;
            for (int c = 0; c < tierCells[tier]; c++, cell++)
            {
                int cx = cell % gridX;
                int cy = cell / gridX;
                for (int sy = 0; sy < div; sy++)
                {
                    for (int sx = 0; sx < div; sx++, tile++)
                    {
                        this.tileCellX[tile] = cx;
                        this.tileCellY[tile] = cy;
                        this.tileSubX[tile] = sx;
                        this.tileSubY[tile] = sy;
                        this.tileSizeDiv[tile] = div;
                    }
                }
            }
        }
        this.tierFirstTile[3] = tile;
    }

    public int getTileSize()
    {
        return this.tileSize;
    }

    public int getAtlasWidth()
    {
        return this.tileSize * this.cellAspectX * this.gridX;
    }

    public int getAtlasHeight()
    {
        return this.tileSize * this.cellAspectY * this.gridY;
    }

    public int getGlTextureId()
    {
        return this.glTextureId;
    }

    public int getFboId(boolean staticLayer)
    {
        if (staticLayer)
        {
            if (!this.staticInitialized)
            {
                this.initStatic();
            }
            return this.staticFboId;
        }
        if (!this.initialized)
        {
            this.init();
        }
        return this.glFboId;
    }

    public int tileCount()
    {
        return this.tileCount;
    }

    public int tierStartTile(int t)
    {
        return this.tierFirstTile[t];
    }

    public int tierTileCount(int t)
    {
        return this.tierFirstTile[t + 1] - this.tierFirstTile[t];
    }

    public int tileTier(int tile)
    {
        if (tile < this.tierFirstTile[1])
        {
            return 0;
        }
        return tile < this.tierFirstTile[2] ? 1 : 2;
    }

    public int tilePixelX(int tile)
    {
        int cellW = this.tileSize * this.cellAspectX;
        return this.tileCellX[tile] * cellW + this.tileSubX[tile] * (cellW / this.tileSizeDiv[tile]);
    }

    public int tilePixelY(int tile)
    {
        int cellH = this.tileSize * this.cellAspectY;
        return this.tileCellY[tile] * cellH + this.tileSubY[tile] * (cellH / this.tileSizeDiv[tile]);
    }

    public int unitSizePx(int tile)
    {
        return this.tileSize / this.tileSizeDiv[tile];
    }

    public void copyStaticToLive(int tile)
    {
        int unit = this.unitSizePx(tile);
        this.copyStaticToLiveRect(this.tilePixelX(tile), this.tilePixelY(tile),
            unit * this.cellAspectX, unit * this.cellAspectY);
    }

    public void copyStaticToLiveRect(int x, int y, int w, int h)
    {
        if (!this.initialized)
        {
            this.init();
        }
        if (!this.staticInitialized)
        {
            this.initStatic();
        }
        GL43.glCopyImageSubData(
            this.staticTextureId, GL11.GL_TEXTURE_2D, 0, x, y, 0,
            this.glTextureId, GL11.GL_TEXTURE_2D, 0, x, y, 0,
            w, h, 1
        );
    }

    private void init()
    {
        int[] ids = this.createAtlas();
        this.glTextureId = ids[0];
        this.glFboId = ids[1];
        this.initialized = true;
        ShadowAllocLog.log(this.debugName + " live depth " + this.getAtlasWidth() + "x" + this.getAtlasHeight(),
            (long) this.getAtlasWidth() * this.getAtlasHeight() * 4L);
    }

    private void initStatic()
    {
        int[] ids = this.createAtlas();
        this.staticTextureId = ids[0];
        this.staticFboId = ids[1];
        this.staticInitialized = true;
        ShadowAllocLog.log(this.debugName + " static depth " + this.getAtlasWidth() + "x" + this.getAtlasHeight(),
            (long) this.getAtlasWidth() * this.getAtlasHeight() * 4L);
    }

    private int[] createAtlas()
    {
        int prevTex = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevFbo = GL11.glGetInteger(GL30.GL_FRAMEBUFFER_BINDING);

        int textureId = GlStateManager._genTexture();
        GlStateManager._bindTexture(textureId);

        GL11.glTexImage2D(
            GL11.GL_TEXTURE_2D, 0, GL30.GL_DEPTH_COMPONENT32F,
            this.getAtlasWidth(), this.getAtlasHeight(), 0,
            GL11.GL_DEPTH_COMPONENT, GL11.GL_FLOAT, (ByteBuffer) null
        );

        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);

        int fboId = GL30.glGenFramebuffers();
        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fboId);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_DEPTH_ATTACHMENT, GL11.GL_TEXTURE_2D, textureId, 0);
        GL11.glDrawBuffer(GL11.GL_NONE);
        GL11.glReadBuffer(GL11.GL_NONE);

        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE)
        {
            throw new IllegalStateException("DepthTileAtlas(" + this.debugName + ") FBO incomplete: 0x" + Integer.toHexString(status));
        }

        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);
        GL11.glViewport(0, 0, this.getAtlasWidth(), this.getAtlasHeight());
        GL11.glClearDepth(1.0);
        GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, prevFbo);
        GlStateManager._bindTexture(prevTex);

        return new int[] { textureId, fboId };
    }

    public long allocatedBytes()
    {
        long layer = (long) this.getAtlasWidth() * this.getAtlasHeight() * 4L;
        long total = 0;
        if (this.glTextureId != 0)
        {
            total += layer;
        }
        if (this.staticTextureId != 0)
        {
            total += layer;
        }
        return total;
    }

    public void delete()
    {
        if (this.initialized)
        {
            GlStateManager._deleteTexture(this.glTextureId);
            GL30.glDeleteFramebuffers(this.glFboId);
            this.glTextureId = 0;
            this.glFboId = 0;
            this.initialized = false;
        }
        if (this.staticInitialized)
        {
            GlStateManager._deleteTexture(this.staticTextureId);
            GL30.glDeleteFramebuffers(this.staticFboId);
            this.staticTextureId = 0;
            this.staticFboId = 0;
            this.staticInitialized = false;
        }
    }

    public void setTileSize(int newSize)
    {
        if (newSize == this.tileSize)
        {
            return;
        }
        this.tileSize = newSize;
        this.delete();
    }
}
