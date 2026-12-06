package mchorse.bbs_mod.ui.model_editor.paint;

import java.util.Arrays;

/**
 * Single RGBA layer in a PaintDocument.
 */
public class PaintLayer
{
    public String name;
    public boolean visible = true;
    public float opacity = 1F;
    public final int width;
    public final int height;
    public final int[] pixels;

    public PaintLayer(String name, int width, int height)
    {
        this.name = name;
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.pixels = new int[this.width * this.height];
    }

    public int getPixel(int x, int y)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return 0;
        }

        return this.pixels[x + y * this.width];
    }

    public void setPixel(int x, int y, int argb)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return;
        }

        this.pixels[x + y * this.width] = argb;
    }

    public void clear()
    {
        Arrays.fill(this.pixels, 0);
    }

    public PaintLayer copy()
    {
        PaintLayer copy = new PaintLayer(this.name, this.width, this.height);

        copy.visible = this.visible;
        copy.opacity = this.opacity;
        System.arraycopy(this.pixels, 0, copy.pixels, 0, this.pixels.length);

        return copy;
    }
}
