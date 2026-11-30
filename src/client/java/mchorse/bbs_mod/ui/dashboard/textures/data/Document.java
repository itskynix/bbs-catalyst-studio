package mchorse.bbs_mod.ui.dashboard.textures.data;

import mchorse.bbs_mod.data.IMapSerializable;
import mchorse.bbs_mod.data.storage.DataFileStorage;
import mchorse.bbs_mod.data.storage.DataGzipStorage;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.IntArrayType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.textures.UITextureEditor;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.resources.Pixels;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class Document implements IMapSerializable
{
    public Link link;

    public final List<TextureLayer> layers = new ArrayList<>();
    public int activeLayerIndex = -1;
    public int width;
    public int height;

    public TextureAnimation animation;

    public boolean removeAnimationOnSave;

    public int revision;

    public static final String EXTENSION = ".dat";

    public static File datFile(File textureFile)
    {
        return new File(textureFile.getParentFile(), textureFile.getName() + EXTENSION);
    }

    public static Document read(Link link, File file)
    {
        try
        {
            BaseType data = new DataGzipStorage(new DataFileStorage(file)).read();

            if (data instanceof MapType map)
            {
                Document document = new Document(link);

                document.fromData(map);

                return document.layers.isEmpty() ? null : document;
            }
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }

        return null;
    }

    public static Document fromPixels(Link link, Pixels pixels)
    {
        Document document = new Document(link);

        document.width = pixels.width;
        document.height = pixels.height;
        document.layers.add(new TextureLayer(UIKeys.TEXTURES_LAYERS_DEFAULT_NAME.format("1").get(), pixels));
        document.activeLayerIndex = 0;

        return document;
    }

    public Document()
    {}

    public Document(Link link)
    {
        this.link = link;
    }

    public TextureLayer getActiveLayer()
    {
        return this.activeLayerIndex >= 0 && this.activeLayerIndex < this.layers.size()
            ? this.layers.get(this.activeLayerIndex)
            : null;
    }

    public int frameWidth()
    {
        return this.animation == null ? this.width : this.animation.frameWidth(this.width, this.height);
    }

    public int frameHeight()
    {
        return this.animation == null ? this.height : this.animation.frameHeight(this.width, this.height);
    }

    public int imageCount()
    {
        return this.animation == null ? 1 : this.animation.imageCount(this.width, this.height);
    }

    public void bakeOffsets()
    {
        for (TextureLayer layer : this.layers)
        {
            if (layer.pixels == null || (layer.offsetX == 0 && layer.offsetY == 0))
            {
                continue;
            }

            Pixels baked = Pixels.fromSize(this.width, this.height);

            copyRect(layer.pixels, 0, 0, baked, layer.offsetX, layer.offsetY, layer.pixels.width, layer.pixels.height);

            layer.pixels.delete();
            layer.pixels = baked;
            layer.offsetX = 0;
            layer.offsetY = 0;
            layer.updateTexture();
        }
    }

    public int appendImage()
    {
        int index = this.imageCount();

        this.resize(this.width, (index + 1) * this.frameHeight());

        return index;
    }

    public int duplicateImage(int image)
    {
        int h = this.frameHeight();
        int copy = this.appendImage();

        for (TextureLayer layer : this.layers)
        {
            copyRect(layer.pixels, 0, image * h, layer.pixels, 0, copy * h, this.width, h);
            layer.updateTexture();
        }

        return copy;
    }

    public void removeImage(int image)
    {
        int h = this.frameHeight();
        int count = this.imageCount();

        if (image < 0 || image >= count || count <= 1)
        {
            return;
        }

        int newHeight = this.height - h;

        for (TextureLayer layer : this.layers)
        {
            Pixels cut = Pixels.fromSize(this.width, newHeight);

            copyRect(layer.pixels, 0, 0, cut, 0, 0, this.width, image * h);
            copyRect(layer.pixels, 0, (image + 1) * h, cut, 0, image * h, this.width, this.height - (image + 1) * h);

            layer.pixels.delete();
            layer.pixels = cut;
            layer.updateTexture();
        }

        this.height = newHeight;

        if (this.animation != null)
        {
            for (TextureAnimation.Frame frame : this.animation.frames)
            {
                if (frame.index > image)
                {
                    frame.index--;
                }
            }
        }
    }

    private static void copyRect(Pixels from, int sx, int sy, Pixels to, int dx, int dy, int w, int h)
    {
        for (int x = 0; x < w; x++)
        {
            for (int y = 0; y < h; y++)
            {
                int fx = sx + x;
                int fy = sy + y;
                int tx = dx + x;
                int ty = dy + y;

                if (fx < 0 || fy < 0 || fx >= from.width || fy >= from.height || tx < 0 || ty < 0 || tx >= to.width || ty >= to.height)
                {
                    continue;
                }

                to.setColor(tx, ty, from.getColor(fx, fy));
            }
        }
    }

    public MapType snapshot()
    {
        MapType data = this.toData();

        if (this.animation != null)
        {
            data.put("animation", this.animation.toData());
        }

        return data;
    }

    public void restore(MapType data)
    {
        this.fromData(data);

        if (data.has("animation"))
        {
            if (this.animation == null)
            {
                this.animation = new TextureAnimation();
            }

            this.animation.fromData(data.getMap("animation"));
        }
        else
        {
            this.animation = null;
        }
    }

    public void resize(int w, int h)
    {
        this.width = w;
        this.height = h;

        for (TextureLayer layer : this.layers)
        {
            if (layer.pixels != null && (layer.pixels.width != w || layer.pixels.height != h))
            {
                Pixels newPixels = Pixels.fromSize(w, h);

                newPixels.draw(layer.pixels, 0, 0);
                layer.pixels.delete();
                layer.pixels = newPixels;
                layer.updateTexture();
            }
        }
    }

    public Color getColorAt(int x, int y)
    {
        if (this.layers.isEmpty())
        {
            return null;
        }

        float r = 0F;
        float g = 0F;
        float b = 0F;
        float a = 0F;

        for (TextureLayer layer : this.layers)
        {
            if (!layer.visible || layer.pixels == null || layer.opacity <= 0F)
            {
                continue;
            }

            int lx = x - layer.offsetX;
            int ly = y - layer.offsetY;

            if (lx < 0 || ly < 0 || lx >= layer.pixels.width || ly >= layer.pixels.height)
            {
                continue;
            }

            Color source = layer.pixels.getColor(lx, ly);

            if (source == null)
            {
                continue;
            }

            float sr = source.r;
            float sg = source.g;
            float sb = source.b;
            float sa = source.a * layer.opacity;

            float outA = 1F - (1F - sa) * (1F - a);

            if (outA > 0F)
            {
                r = (sr * sa + r * a * (1F - sa)) / outA;
                g = (sg * sa + g * a * (1F - sa)) / outA;
                b = (sb * sa + b * a * (1F - sa)) / outA;
            }

            a = outA;
        }

        return new Color(r, g, b, a);
    }

    public Pixels flatten()
    {
        if (this.layers.isEmpty())
        {
            return null;
        }

        Pixels output = Pixels.fromSize(this.width, this.height);

        for (TextureLayer layer : this.layers)
        {
            if (layer.visible && layer.pixels != null && layer.opacity > 0F)
            {
                output.draw(layer.pixels, layer.offsetX, layer.offsetY, layer.opacity);
            }
        }

        output.rewindBuffer();

        return output;
    }

    public void delete()
    {
        for (TextureLayer layer : this.layers)
        {
            layer.delete();
        }

        this.layers.clear();
        this.activeLayerIndex = -1;
    }

    public void write(File file)
    {
        try
        {
            if (file.getParentFile() != null)
            {
                file.getParentFile().mkdirs();
            }

            new DataGzipStorage(new DataFileStorage(file)).write(this.toData());
        }
        catch (Exception e)
        {
            e.printStackTrace();
        }
    }

    @Override
    public void toData(MapType data)
    {
        data.putInt("width", this.width);
        data.putInt("height", this.height);
        data.putInt("active", this.activeLayerIndex);

        ListType layersData = new ListType();

        for (TextureLayer layer : this.layers)
        {
            MapType layerData = new MapType();

            layerData.putString("name", layer.name);
            layerData.putFloat("opacity", layer.opacity);
            layerData.putBool("visible", layer.visible);
            layerData.putInt("offsetX", layer.offsetX);
            layerData.putInt("offsetY", layer.offsetY);
            layerData.put("pixels", new IntArrayType(toARGB(layer.pixels)));

            layersData.add(layerData);
        }

        data.put("layers", layersData);
    }

    @Override
    public void fromData(MapType data)
    {
        this.delete();

        this.width = data.getInt("width");
        this.height = data.getInt("height");

        int count = this.width * this.height;
        ListType layersData = data.getList("layers");

        if (layersData != null)
        {
            for (int i = 0; i < layersData.size(); i++)
            {
                MapType layerData = layersData.getMap(i);

                if (layerData == null)
                {
                    continue;
                }

                Pixels pixels = Pixels.fromIntArray(this.width, this.height, readARGB(layerData.get("pixels"), count));
                TextureLayer layer = new TextureLayer(layerData.getString("name", UIKeys.TEXTURES_LAYERS_DEFAULT_NAME.format("1").get()), pixels);

                layer.opacity = layerData.getFloat("opacity", 1F);
                layer.visible = layerData.getBool("visible", true);
                layer.offsetX = layerData.getInt("offsetX", 0);
                layer.offsetY = layerData.getInt("offsetY", 0);

                this.layers.add(layer);
            }
        }

        this.activeLayerIndex = this.layers.isEmpty()
            ? -1
            : MathUtils.clamp(data.getInt("active", 0), 0, this.layers.size() - 1);
    }

    private static int[] toARGB(Pixels pixels)
    {
        int count = pixels.getCount();
        int[] argb = new int[count];

        for (int i = 0; i < count; i++)
        {
            Color color = pixels.getColor(i);

            argb[i] = color == null ? 0 : color.getARGBColor();
        }

        return argb;
    }

    private static int[] readARGB(BaseType type, int count)
    {
        if (type instanceof IntArrayType array && array.value.length >= count)
        {
            return array.value;
        }

        return new int[count];
    }
}
