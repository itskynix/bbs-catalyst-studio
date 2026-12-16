package mchorse.bbs_mod.forms.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.DissolveMask;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.colors.Color;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

public final class TextureTransitionCompositor
{
    private static final int MAX_ENTRIES = 16;
    private static final int MAX_TEXELS = 2048 * 2048;
    private static final int STEPS = 256;

    private static final Map<Key, Entry> ENTRIES = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<Texture, Boolean> OUTPUTS = Collections.synchronizedMap(new IdentityHashMap<>());

    private TextureTransitionCompositor()
    {}

    public static Texture apply(Form form, ModelInstance model, String material, Texture texture)
    {
        if (form == null || texture == null || form.effects.isEmpty() || !texture.isValid() || OUTPUTS.containsKey(texture))
        {
            return texture;
        }

        TextureTransitionEffect effect = null;

        for (TextureTransitionEffect candidate : form.effects.active(TextureTransitionEffect.class))
        {
            if (candidate.hasTarget())
            {
                effect = candidate;

                break;
            }
        }

        if (effect == null)
        {
            return texture;
        }

        float progress = Math.max(0F, Math.min(1F, effect.getProgress()));

        if (progress <= 0F)
        {
            return texture;
        }

        if (texture.width <= 0 || texture.height <= 0 || texture.width * texture.height > MAX_TEXELS)
        {
            return texture;
        }

        try
        {
            Link link = effect.target.get();
            Texture other = BBSModClient.getTextures().getTexture(link);

            if (other == null || !other.isValid() || other == BBSModClient.getTextures().getError() || other.width <= 0 || other.height <= 0)
            {
                return texture;
            }

            Key key = new Key(effect, texture.id, material == null ? "" : material);
            Entry entry = ENTRIES.get(key);

            if (entry == null)
            {
                entry = new Entry();
                ENTRIES.put(key, entry);
                trim();
            }

            return entry.update(effect, model, material, texture, other, progress);
        }
        catch (Throwable e)
        {
            return texture;
        }
    }

    private static void trim()
    {
        Iterator<Entry> it = ENTRIES.values().iterator();

        while (ENTRIES.size() > MAX_ENTRIES && it.hasNext())
        {
            it.next().delete();
            it.remove();
        }
    }

    private static byte[] read(Texture texture)
    {
        ByteBuffer buffer = MemoryUtil.memAlloc(texture.width * texture.height * 4);

        try
        {
            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(texture.id);
            GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 1);
            GL11.glGetTexImage(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buffer);

            byte[] bytes = new byte[texture.width * texture.height * 4];

            buffer.get(0, bytes);

            return bytes;
        }
        finally
        {
            MemoryUtil.memFree(buffer);
        }
    }

    private static float hash(int x, int y, int seed)
    {
        int h = x * 374761393 + y * 668265263 + seed * 1274126177;

        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;

        return (h & 0xFFFFFF) / (float) 0x1000000;
    }

    private static class Key
    {
        private final TextureTransitionEffect effect;
        private final int source;
        private final String material;

        public Key(TextureTransitionEffect effect, int source, String material)
        {
            this.effect = effect;
            this.source = source;
            this.material = material;
        }

        @Override
        public boolean equals(Object object)
        {
            return object instanceof Key key && key.effect == this.effect && key.source == this.source && key.material.equals(this.material);
        }

        @Override
        public int hashCode()
        {
            return (System.identityHashCode(this.effect) * 31 + this.source) * 31 + this.material.hashCode();
        }
    }

    private static class Entry
    {
        private int sourceId = -1;
        private int sourceWidth;
        private int sourceHeight;
        private int otherId = -1;
        private int otherWidth;
        private int otherHeight;

        private byte[] source;
        private byte[] other;
        private float[] field;
        private ModelInstance fieldModel;
        private int fieldDirection = -1;
        private Texture output;
        private ByteBuffer buffer;
        private long outputKey = Long.MIN_VALUE;

        public Texture update(TextureTransitionEffect effect, ModelInstance model, String material, Texture texture, Texture otherTexture, float progress)
        {
            boolean changed = false;

            if (this.source == null || this.sourceId != texture.id || this.sourceWidth != texture.width || this.sourceHeight != texture.height)
            {
                this.source = read(texture);
                this.sourceId = texture.id;
                this.sourceWidth = texture.width;
                this.sourceHeight = texture.height;
                this.other = null;
                this.field = null;
                this.freeBuffer();
                changed = true;
            }

            int direction = effect.direction.get();

            if (effect.mode.get() == TextureTransitionEffect.MODE_LINEAR && (this.field == null || this.fieldModel != model || this.fieldDirection != direction))
            {
                this.field = DissolveMask.axisField(model, texture, material, direction);
                this.fieldModel = model;
                this.fieldDirection = direction;
                changed = true;
            }

            if (this.other == null || this.otherId != otherTexture.id || this.otherWidth != otherTexture.width || this.otherHeight != otherTexture.height)
            {
                this.other = this.resample(read(otherTexture), otherTexture.width, otherTexture.height);
                this.otherId = otherTexture.id;
                this.otherWidth = otherTexture.width;
                this.otherHeight = otherTexture.height;
                changed = true;
            }

            int step = Math.round(progress * STEPS);
            int mode = effect.mode.get();
            int block = Math.max(1, effect.blockSize.get());
            int edge = Math.round(effect.edge.get() * 100F);
            int seed = effect.seed.get();
            Color color = effect.edgeColor.get();

            long key = step;

            key = key * 31L + mode;
            key = key * 31L + direction;
            key = key * 31L + block;
            key = key * 31L + edge;
            key = key * 31L + seed;
            key = key * 31L + color.getARGBColor();
            key = key * 31L + this.sourceId;
            key = key * 31L + this.otherId;

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);

            if (this.output == null)
            {
                this.output = new Texture();
                RenderSystem.bindTexture(this.output.id);
                this.output.setFilter(texture.getFilter() == GL11.GL_LINEAR ? GL11.GL_LINEAR : GL11.GL_NEAREST);
                OUTPUTS.put(this.output, Boolean.TRUE);
                changed = true;
            }

            if (changed || this.outputKey != key)
            {
                this.upload(step / (float) STEPS, mode, block, edge / 100F, seed, color);
                this.outputKey = key;
            }

            return this.output;
        }

        private byte[] resample(byte[] pixels, int width, int height)
        {
            int w = this.sourceWidth;
            int h = this.sourceHeight;

            if (width == w && height == h)
            {
                return pixels;
            }

            byte[] result = new byte[w * h * 4];

            for (int y = 0; y < h; y++)
            {
                int sy = Math.min(height - 1, y * height / h);

                for (int x = 0; x < w; x++)
                {
                    int sx = Math.min(width - 1, x * width / w);

                    System.arraycopy(pixels, (sy * width + sx) * 4, result, (y * w + x) * 4, 4);
                }
            }

            return result;
        }

        private void upload(float progress, int mode, int block, float edge, int seed, Color color)
        {
            int w = this.sourceWidth;
            int h = this.sourceHeight;

            if (this.buffer == null)
            {
                this.buffer = MemoryUtil.memAlloc(w * h * 4);
            }

            byte edgeR = (byte) Math.round(color.r * 255F);
            byte edgeG = (byte) Math.round(color.g * 255F);
            byte edgeB = (byte) Math.round(color.b * 255F);
            float threshold = progress * (1F + edge);

            for (int y = 0; y < h; y++)
            {
                for (int x = 0; x < w; x++)
                {
                    int p = (y * w + x) * 4;

                    if (mode == TextureTransitionEffect.MODE_BLEND)
                    {
                        for (int c = 0; c < 4; c++)
                        {
                            int a = this.source[p + c] & 0xFF;
                            int b = this.other[p + c] & 0xFF;

                            this.buffer.put(p + c, (byte) Math.round(a + (b - a) * progress));
                        }

                        continue;
                    }

                    float value;

                    if (mode == TextureTransitionEffect.MODE_LINEAR)
                    {
                        value = this.field == null ? (float) y / Math.max(1, h - 1) : this.field[y * w + x];

                        if (Float.isNaN(value))
                        {
                            this.copy(this.source, p);

                            continue;
                        }

                        value *= 0.999F;
                    }
                    else
                    {
                        value = hash(x / block, y / block, seed);
                    }

                    if (value < threshold - edge)
                    {
                        this.copy(this.other, p);
                    }
                    else if (value < threshold)
                    {
                        this.buffer.put(p, edgeR);
                        this.buffer.put(p + 1, edgeG);
                        this.buffer.put(p + 2, edgeB);
                        this.buffer.put(p + 3, (byte) Math.max(this.source[p + 3] & 0xFF, this.other[p + 3] & 0xFF));
                    }
                    else
                    {
                        this.copy(this.source, p);
                    }
                }
            }

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(this.output.id);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            this.output.uploadTexture(GL11.GL_TEXTURE_2D, 0, w, h, this.buffer);
        }

        private void copy(byte[] from, int p)
        {
            this.buffer.put(p, from[p]);
            this.buffer.put(p + 1, from[p + 1]);
            this.buffer.put(p + 2, from[p + 2]);
            this.buffer.put(p + 3, from[p + 3]);
        }

        private void freeBuffer()
        {
            if (this.buffer != null)
            {
                MemoryUtil.memFree(this.buffer);
                this.buffer = null;
            }
        }

        public void delete()
        {
            if (this.output != null)
            {
                OUTPUTS.remove(this.output);
                this.output.delete();
                this.output = null;
            }

            this.freeBuffer();
            this.source = null;
            this.other = null;
        }
    }
}
