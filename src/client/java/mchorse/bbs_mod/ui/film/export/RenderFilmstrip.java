package mchorse.bbs_mod.ui.film.export;

import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

public class RenderFilmstrip
{
    private static final int CELL_W = 256;
    private static final int CELL_H = 144;
    private static final int SCRATCH_LEVEL = 2;
    private static final int PICTURE_MAX_W = 1280;
    private static final long REFRESH_MS = 400L;

    private int count = 1;
    private boolean[] filled = new boolean[1];
    private boolean[] settled = new boolean[1];
    private long lastCapture;

    private int readFbo;
    private int drawFbo;
    private int scratch;
    private int atlas;
    private int picture;
    private int pictureW;
    private int pictureH;

    public void reset(int count)
    {
        this.delete();

        this.count = Math.max(1, count);
        this.filled = new boolean[this.count];
        this.settled = new boolean[this.count];
        this.lastCapture = 0L;
    }

    public int getCount()
    {
        return this.count;
    }

    public boolean isFilled(int cell)
    {
        return this.filled[cell];
    }

    public int getAtlas()
    {
        return this.atlas;
    }

    public int getAtlasWidth()
    {
        return this.count * CELL_W;
    }

    public int getAtlasHeight()
    {
        return CELL_H;
    }

    public int getCellWidth()
    {
        return CELL_W;
    }

    public int getPicture()
    {
        return this.picture;
    }

    public int getPictureWidth()
    {
        return this.pictureW;
    }

    public int getPictureHeight()
    {
        return this.pictureH;
    }

    public void capture(int fbo, int x, int y, int w, int h, float progress)
    {
        int cell = Math.max(0, Math.min(this.count - 1, (int) (progress * this.count)));
        long now = System.currentTimeMillis();
        boolean halfway = progress * this.count - cell >= 0.5F;

        if (this.settled[cell] || w <= 0 || h <= 0 || this.filled[cell] && !halfway && now - this.lastCapture < REFRESH_MS)
        {
            return;
        }

        this.lastCapture = now;
        this.filled[cell] = true;
        this.settled[cell] = halfway;

        int cropW = Math.min(w, Math.max(1, h * CELL_W / CELL_H));
        int cropH = Math.min(h, Math.max(1, w * CELL_H / CELL_W));
        int cropX = x + (w - cropW) / 2;
        int cropY = y + (h - cropH) / 2;

        this.withState(() ->
        {
            int scratchW = CELL_W << SCRATCH_LEVEL;
            int scratchH = CELL_H << SCRATCH_LEVEL;

            if (this.scratch == 0)
            {
                this.scratch = createTexture(scratchW, scratchH);
                this.atlas = createTexture(this.getAtlasWidth(), CELL_H);
            }

            attach(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo, this.scratch, 0);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
            GL30.glBlitFramebuffer(cropX, cropY, cropX + cropW, cropY + cropH, 0, 0, scratchW, scratchH, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

            GlStateManager._bindTexture(this.scratch);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, SCRATCH_LEVEL);
            GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);

            attach(GL30.GL_READ_FRAMEBUFFER, this.readFbo, this.scratch, SCRATCH_LEVEL);
            attach(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo, this.atlas, 0);
            GL30.glBlitFramebuffer(0, 0, CELL_W, CELL_H, cell * CELL_W, 0, (cell + 1) * CELL_W, CELL_H, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
        });
    }

    public void capturePicture(int fbo, int x, int y, int w, int h)
    {
        int targetW = Math.min(PICTURE_MAX_W, w);
        int targetH = Math.max(1, Math.round(targetW * h / (float) Math.max(1, w)));

        if (w <= 0 || h <= 0)
        {
            return;
        }

        this.withState(() ->
        {
            if (this.picture == 0 || this.pictureW != targetW || this.pictureH != targetH)
            {
                deleteTexture(this.picture);

                this.picture = createTexture(targetW, targetH);
                this.pictureW = targetW;
                this.pictureH = targetH;
            }

            attach(GL30.GL_DRAW_FRAMEBUFFER, this.drawFbo, this.picture, 0);
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
            GL30.glBlitFramebuffer(x, y, x + w, y + h, 0, 0, targetW, targetH, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);
        });
    }

    private void withState(Runnable runnable)
    {
        int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int texture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);

        if (this.readFbo == 0)
        {
            this.readFbo = GL30.glGenFramebuffers();
            this.drawFbo = GL30.glGenFramebuffers();
        }

        GL11.glDisable(GL11.GL_SCISSOR_TEST);

        try
        {
            runnable.run();
        }
        finally
        {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw);
            GlStateManager._bindTexture(texture);

            if (scissor)
            {
                GL11.glEnable(GL11.GL_SCISSOR_TEST);
            }
        }
    }

    private static void attach(int target, int fbo, int texture, int level)
    {
        GL30.glBindFramebuffer(target, fbo);
        GL30.glFramebufferTexture2D(target, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, texture, level);
    }

    private static int createTexture(int w, int h)
    {
        int id = GlStateManager._genTexture();

        GlStateManager._bindTexture(id);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGB8, w, h, 0, GL11.GL_RGB, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);

        return id;
    }

    private static void deleteTexture(int id)
    {
        if (id != 0)
        {
            GlStateManager._deleteTexture(id);
        }
    }

    public void delete()
    {
        deleteTexture(this.scratch);
        deleteTexture(this.atlas);
        deleteTexture(this.picture);

        if (this.readFbo != 0)
        {
            GL30.glDeleteFramebuffers(this.readFbo);
            GL30.glDeleteFramebuffers(this.drawFbo);
        }

        this.scratch = 0;
        this.atlas = 0;
        this.picture = 0;
        this.pictureW = 0;
        this.pictureH = 0;
        this.readFbo = 0;
        this.drawFbo = 0;
    }
}
