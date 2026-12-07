package mchorse.bbs_mod.ui.model_editor.paint;

import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.PNGEncoder;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * Layered pixel document with undo/redo snapshots, brush/flood-fill operations,
 * live GPU upload, and PNG disk export.
 */
public class PaintDocument
{
    private static final int MAX_UNDO = 40;

    public int width = 64;
    public int height = 64;

    public final List<PaintLayer> layers = new ArrayList<>();
    public int activeIndex;
    public int[] composite = new int[64 * 64];
    public boolean dirty;

    private final List<Snapshot> undoStack = new ArrayList<>();
    private final List<Snapshot> redoStack = new ArrayList<>();
    private Snapshot pendingStroke;

    public PaintDocument()
    {
        this.createBlank(64, 64);
    }

    public PaintLayer getActiveLayer()
    {
        if (this.layers.isEmpty())
        {
            return null;
        }

        this.activeIndex = Math.max(0, Math.min(this.activeIndex, this.layers.size() - 1));

        return this.layers.get(this.activeIndex);
    }

    public void createBlank(int width, int height)
    {
        this.width = Math.max(1, width);
        this.height = Math.max(1, height);
        this.layers.clear();
        this.layers.add(new PaintLayer("Base", this.width, this.height));
        this.activeIndex = 0;
        this.composite = new int[this.width * this.height];
        this.undoStack.clear();
        this.redoStack.clear();
        this.pendingStroke = null;
        this.dirty = false;
        this.flatten();
    }

    public void loadFromTexture(Texture texture)
    {
        if (texture == null || !texture.isValid() || texture.width <= 0 || texture.height <= 0)
        {
            this.createBlank(64, 64);

            return;
        }

        Pixels pixels = Texture.pixelsFromTexture(texture);

        if (pixels == null)
        {
            this.createBlank(64, 64);

            return;
        }

        try
        {
            this.width = pixels.width;
            this.height = pixels.height;
            this.layers.clear();

            PaintLayer base = new PaintLayer("Base", this.width, this.height);

            for (int y = 0; y < this.height; y++)
            {
                for (int x = 0; x < this.width; x++)
                {
                    Color c = pixels.getColor(x, y);

                    if (c != null)
                    {
                        base.setPixel(x, y, c.getARGBColor());
                    }
                }
            }

            this.layers.add(base);
            this.activeIndex = 0;
            this.composite = new int[this.width * this.height];
            this.undoStack.clear();
            this.redoStack.clear();
            this.pendingStroke = null;
            this.dirty = false;
            this.flatten();
        }
        finally
        {
            pixels.delete();
        }
    }

    public void applyTemplate(SkinTemplates template)
    {
        if (template == null)
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());

        int size = template.size;

        if (this.width != size || this.height != size)
        {
            this.width = size;
            this.height = size;
            this.layers.clear();
            this.layers.add(new PaintLayer("Base", size, size));
            this.activeIndex = 0;
            this.composite = new int[size * size];
        }

        PaintLayer layer = this.getActiveLayer();

        if (layer != null)
        {
            int[] generated = template.generate();

            System.arraycopy(generated, 0, layer.pixels, 0, Math.min(generated.length, layer.pixels.length));
        }

        this.dirty = true;
        this.flatten();
    }

    public void beginStroke()
    {
        if (this.pendingStroke == null)
        {
            this.pendingStroke = this.captureSnapshot();
        }
    }

    public void endStroke()
    {
        if (this.pendingStroke != null)
        {
            this.pushUndoSnapshot(this.pendingStroke);
            this.pendingStroke = null;
        }
    }

    public boolean canUndo()
    {
        return !this.undoStack.isEmpty();
    }

    public boolean canRedo()
    {
        return !this.redoStack.isEmpty();
    }

    public boolean undo()
    {
        if (this.undoStack.isEmpty())
        {
            return false;
        }

        this.redoStack.add(this.captureSnapshot());
        this.restoreSnapshot(this.undoStack.remove(this.undoStack.size() - 1));
        this.dirty = true;

        return true;
    }

    public boolean redo()
    {
        if (this.redoStack.isEmpty())
        {
            return false;
        }

        this.undoStack.add(this.captureSnapshot());
        this.restoreSnapshot(this.redoStack.remove(this.redoStack.size() - 1));
        this.dirty = true;

        return true;
    }

    public boolean paintLine(int x0, int y0, int x1, int y1, int argb, int brushSize, float opacity, boolean erase, boolean mirrorX)
    {
        PaintLayer layer = this.getActiveLayer();

        if (layer == null)
        {
            return false;
        }

        boolean changed = false;
        int dx = Math.abs(x1 - x0);
        int dy = Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx - dy;
        int x = x0;
        int y = y0;

        while (true)
        {
            changed |= this.paintDab(layer, x, y, argb, brushSize, opacity, erase);

            if (mirrorX)
            {
                changed |= this.paintDab(layer, this.width - 1 - x, y, argb, brushSize, opacity, erase);
            }

            if (x == x1 && y == y1)
            {
                break;
            }

            int e2 = 2 * err;

            if (e2 > -dy)
            {
                err -= dy;
                x += sx;
            }

            if (e2 < dx)
            {
                err += dx;
                y += sy;
            }
        }

        if (changed)
        {
            this.dirty = true;
            this.flatten();
        }

        return changed;
    }

    private boolean paintDab(PaintLayer layer, int cx, int cy, int argb, int brushSize, float opacity, boolean erase)
    {
        int size = Math.max(1, brushSize);
        int start = -(size / 2);
        int end = start + size;
        boolean changed = false;

        for (int dy = start; dy < end; dy++)
        {
            for (int dx = start; dx < end; dx++)
            {
                int px = cx + dx;
                int py = cy + dy;

                if (px < 0 || py < 0 || px >= this.width || py >= this.height)
                {
                    continue;
                }

                int prev = layer.getPixel(px, py);
                int next = erase ? erasePixel(prev, opacity) : blendPixel(prev, argb, opacity);

                if (prev != next)
                {
                    layer.setPixel(px, py, next);
                    changed = true;
                }
            }
        }

        return changed;
    }

    public boolean floodFill(int startX, int startY, int argb, boolean mirrorX)
    {
        PaintLayer layer = this.getActiveLayer();

        if (layer == null || startX < 0 || startY < 0 || startX >= this.width || startY >= this.height)
        {
            return false;
        }

        this.pushUndoSnapshot(this.captureSnapshot());

        boolean changed = this.floodFillSingle(layer, startX, startY, argb);

        if (mirrorX)
        {
            changed |= this.floodFillSingle(layer, this.width - 1 - startX, startY, argb);
        }

        if (changed)
        {
            this.dirty = true;
            this.flatten();
        }
        else if (!this.undoStack.isEmpty())
        {
            this.undoStack.remove(this.undoStack.size() - 1);
        }

        return changed;
    }

    private boolean floodFillSingle(PaintLayer layer, int startX, int startY, int replacement)
    {
        int target = layer.getPixel(startX, startY);

        if (target == replacement)
        {
            return false;
        }

        boolean[] visited = new boolean[this.width * this.height];
        Deque<Integer> queue = new ArrayDeque<>();

        queue.add(startX + startY * this.width);
        visited[startX + startY * this.width] = true;

        boolean changed = false;

        while (!queue.isEmpty())
        {
            int idx = queue.poll();
            int x = idx % this.width;
            int y = idx / this.width;

            if (layer.pixels[idx] != target)
            {
                continue;
            }

            layer.pixels[idx] = replacement;
            changed = true;

            this.enqueueIfMatch(layer, x - 1, y, target, visited, queue);
            this.enqueueIfMatch(layer, x + 1, y, target, visited, queue);
            this.enqueueIfMatch(layer, x, y - 1, target, visited, queue);
            this.enqueueIfMatch(layer, x, y + 1, target, visited, queue);
        }

        return changed;
    }

    private void enqueueIfMatch(PaintLayer layer, int x, int y, int target, boolean[] visited, Deque<Integer> queue)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return;
        }

        int idx = x + y * this.width;

        if (!visited[idx] && layer.pixels[idx] == target)
        {
            visited[idx] = true;
            queue.add(idx);
        }
    }

    public int sampleColor(int x, int y)
    {
        if (x < 0 || y < 0 || x >= this.width || y >= this.height)
        {
            return 0;
        }

        return this.composite[x + y * this.width];
    }

    public void addLayer(String name)
    {
        this.pushUndoSnapshot(this.captureSnapshot());
        this.layers.add(Math.min(this.activeIndex + 1, this.layers.size()), new PaintLayer(name, this.width, this.height));
        this.activeIndex = Math.min(this.activeIndex + 1, this.layers.size() - 1);
        this.dirty = true;
        this.flatten();
    }

    private static PaintLayer layerClipboard;

    public boolean addImageLayer(String name, File file)
    {
        java.awt.image.BufferedImage image;

        try
        {
            image = javax.imageio.ImageIO.read(file);
        }
        catch (IOException e)
        {
            return false;
        }

        if (image == null)
        {
            return false;
        }

        PaintLayer layer = new PaintLayer(name, this.width, this.height);
        int w = Math.min(image.getWidth(), this.width);
        int h = Math.min(image.getHeight(), this.height);

        for (int y = 0; y < h; y++)
        {
            for (int x = 0; x < w; x++)
            {
                layer.setPixel(x, y, image.getRGB(x, y));
            }
        }

        this.pushUndoSnapshot(this.captureSnapshot());
        this.layers.add(Math.min(this.activeIndex + 1, this.layers.size()), layer);
        this.activeIndex = Math.min(this.activeIndex + 1, this.layers.size() - 1);
        this.dirty = true;
        this.flatten();

        return true;
    }

    public boolean copyActiveLayer()
    {
        PaintLayer active = this.getActiveLayer();

        if (active == null)
        {
            return false;
        }

        layerClipboard = active.copy();

        return true;
    }

    public boolean pasteLayer()
    {
        if (layerClipboard == null)
        {
            return false;
        }

        PaintLayer layer = new PaintLayer(layerClipboard.name, this.width, this.height);
        int w = Math.min(layerClipboard.width, this.width);
        int h = Math.min(layerClipboard.height, this.height);

        for (int y = 0; y < h; y++)
        {
            for (int x = 0; x < w; x++)
            {
                layer.setPixel(x, y, layerClipboard.getPixel(x, y));
            }
        }

        layer.visible = layerClipboard.visible;
        layer.opacity = layerClipboard.opacity;

        this.pushUndoSnapshot(this.captureSnapshot());
        this.layers.add(Math.min(this.activeIndex + 1, this.layers.size()), layer);
        this.activeIndex = Math.min(this.activeIndex + 1, this.layers.size() - 1);
        this.dirty = true;
        this.flatten();

        return true;
    }

    public void duplicateActiveLayer()
    {
        PaintLayer active = this.getActiveLayer();

        if (active == null)
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());

        PaintLayer copy = active.copy();

        copy.name = active.name + " Copy";
        this.layers.add(this.activeIndex + 1, copy);
        this.activeIndex += 1;
        this.dirty = true;
        this.flatten();
    }

    public void removeActiveLayer()
    {
        if (this.layers.size() <= 1)
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());
        this.layers.remove(this.activeIndex);
        this.activeIndex = Math.max(0, Math.min(this.activeIndex, this.layers.size() - 1));
        this.dirty = true;
        this.flatten();
    }

    public void moveActiveLayer(int delta)
    {
        int next = this.activeIndex + delta;

        if (next < 0 || next >= this.layers.size())
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());

        PaintLayer layer = this.layers.remove(this.activeIndex);

        this.layers.add(next, layer);
        this.activeIndex = next;
        this.dirty = true;
        this.flatten();
    }

    public void mergeDown()
    {
        if (this.activeIndex <= 0 || this.activeIndex >= this.layers.size())
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());

        PaintLayer top = this.layers.get(this.activeIndex);
        PaintLayer bottom = this.layers.get(this.activeIndex - 1);

        for (int i = 0; i < bottom.pixels.length; i++)
        {
            bottom.pixels[i] = blendPixel(bottom.pixels[i], top.pixels[i], top.opacity);
        }

        this.layers.remove(this.activeIndex);
        this.activeIndex -= 1;
        this.dirty = true;
        this.flatten();
    }

    public void setLayerVisible(int index, boolean visible)
    {
        if (index < 0 || index >= this.layers.size())
        {
            return;
        }

        PaintLayer layer = this.layers.get(index);

        if (layer.visible == visible)
        {
            return;
        }

        this.pushUndoSnapshot(this.captureSnapshot());
        layer.visible = visible;
        this.dirty = true;
        this.flatten();
    }

    public void setLayerOpacity(int index, float opacity)
    {
        if (index < 0 || index >= this.layers.size())
        {
            return;
        }

        PaintLayer layer = this.layers.get(index);
        float clamped = Math.max(0F, Math.min(1F, opacity));

        if (Math.abs(layer.opacity - clamped) < 1E-4F)
        {
            return;
        }

        layer.opacity = clamped;
        this.dirty = true;
        this.flatten();
    }

    public void flatten()
    {
        if (this.composite.length != this.width * this.height)
        {
            this.composite = new int[this.width * this.height];
        }

        Arrays.fill(this.composite, 0);

        for (PaintLayer layer : this.layers)
        {
            if (!layer.visible || layer.opacity <= 0F)
            {
                continue;
            }

            for (int i = 0; i < this.composite.length; i++)
            {
                int src = layer.pixels[i];

                if ((src >>> 24) == 0)
                {
                    continue;
                }

                this.composite[i] = blendPixel(this.composite[i], src, layer.opacity);
            }
        }
    }

    public void uploadToTexture(Texture texture)
    {
        if (texture == null || !texture.isValid())
        {
            return;
        }

        Pixels pixels = this.toPixels();

        pixels.rewindBuffer();
        texture.bind();
        texture.setFilter(GL11.GL_NEAREST);
        /* Texture.uploadTexture deletes the Pixels buffer internally. */
        texture.uploadTexture(pixels);
        texture.unbind();
    }

    public void saveToPng(File file) throws IOException
    {
        if (file == null)
        {
            throw new IOException("Target PNG file is null");
        }

        if (file.getParentFile() != null && !file.getParentFile().exists())
        {
            file.getParentFile().mkdirs();
        }

        Pixels pixels = this.toPixels();

        try
        {
            pixels.rewindBuffer();
            PNGEncoder.writeToFile(pixels, file);
            this.dirty = false;
        }
        finally
        {
            pixels.delete();
        }
    }

    private Pixels toPixels()
    {
        return Pixels.fromIntArray(this.width, this.height, this.composite);
    }

    private void pushUndoSnapshot(Snapshot snapshot)
    {
        this.undoStack.add(snapshot);
        this.redoStack.clear();

        if (this.undoStack.size() > MAX_UNDO)
        {
            this.undoStack.remove(0);
        }
    }

    private Snapshot captureSnapshot()
    {
        List<PaintLayer> copies = new ArrayList<>(this.layers.size());

        for (PaintLayer layer : this.layers)
        {
            copies.add(layer.copy());
        }

        return new Snapshot(this.width, this.height, this.activeIndex, copies);
    }

    private void restoreSnapshot(Snapshot snapshot)
    {
        this.width = snapshot.width;
        this.height = snapshot.height;
        this.activeIndex = snapshot.activeIndex;
        this.layers.clear();

        for (PaintLayer layer : snapshot.layers)
        {
            this.layers.add(layer.copy());
        }

        this.flatten();
    }

    private static int blendPixel(int dst, int src, float opacity)
    {
        float sa = ((src >>> 24) & 0xFF) / 255F * Math.max(0F, Math.min(1F, opacity));

        if (sa <= 0F)
        {
            return dst;
        }

        float da = ((dst >>> 24) & 0xFF) / 255F;
        float outA = sa + da * (1F - sa);

        if (outA <= 0F)
        {
            return 0;
        }

        float sr = ((src >>> 16) & 0xFF) / 255F;
        float sg = ((src >>> 8) & 0xFF) / 255F;
        float sb = (src & 0xFF) / 255F;

        float dr = ((dst >>> 16) & 0xFF) / 255F;
        float dg = ((dst >>> 8) & 0xFF) / 255F;
        float db = (dst & 0xFF) / 255F;

        float r = (sr * sa + dr * da * (1F - sa)) / outA;
        float g = (sg * sa + dg * da * (1F - sa)) / outA;
        float b = (sb * sa + db * da * (1F - sa)) / outA;

        int ia = Math.round(Math.max(0F, Math.min(1F, outA)) * 255F);
        int ir = Math.round(Math.max(0F, Math.min(1F, r)) * 255F);
        int ig = Math.round(Math.max(0F, Math.min(1F, g)) * 255F);
        int ib = Math.round(Math.max(0F, Math.min(1F, b)) * 255F);

        return (ia << 24) | (ir << 16) | (ig << 8) | ib;
    }

    private static int erasePixel(int dst, float opacity)
    {
        int da = (dst >>> 24) & 0xFF;

        if (da == 0)
        {
            return 0;
        }

        float nextA = (da / 255F) * Math.max(0F, 1F - Math.max(0F, Math.min(1F, opacity)));
        int ia = Math.round(nextA * 255F);

        return ia <= 0 ? 0 : (ia << 24) | (dst & 0x00FFFFFF);
    }

    private record Snapshot(int width, int height, int activeIndex, List<PaintLayer> layers)
    {}
}
