package mchorse.bbs_mod.forms.effects;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.forms.Form;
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

public final class GlintCompositor
{
    private static final int MAX_ENTRIES = 16;
    private static final int MAX_TEXELS = 1024 * 1024;
    private static final float STEPS_PER_SECOND = 24F;
    private static final int TARGET_SIZE = 256;
    private static final Link VANILLA = Link.create("minecraft:textures/misc/enchanted_glint_item.png");

    private static final Map<Key, Entry> ENTRIES = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<Texture, Boolean> OUTPUTS = Collections.synchronizedMap(new IdentityHashMap<>());

    private static GlintEffect current;
    private static Form currentForm;
    private static Texture blank;

    private GlintCompositor()
    {}

    public static void begin(Form form, GlintEffect effect)
    {
        currentForm = form;
        current = effect;
    }

    public static void end()
    {
        currentForm = null;
        current = null;
    }

    public static boolean isActive(Form form)
    {
        return current != null && currentForm == form;
    }

    public static Texture apply(Texture texture)
    {
        if (texture == null || !texture.isValid() || texture.width <= 0 || texture.height <= 0 || texture.width * texture.height > MAX_TEXELS || OUTPUTS.containsKey(texture))
        {
            return blank();
        }

        try
        {
            Key key = new Key(current, texture.id);
            Entry entry = ENTRIES.get(key);

            if (entry == null)
            {
                entry = new Entry();
                ENTRIES.put(key, entry);
                trim();
            }

            return entry.update(current, texture);
        }
        catch (Throwable e)
        {
            return blank();
        }
    }

    private static Texture blank()
    {
        if (blank == null)
        {
            blank = new Texture();

            ByteBuffer buffer = MemoryUtil.memCalloc(4);

            try
            {
                RenderSystem.activeTexture(GL13.GL_TEXTURE0);
                RenderSystem.bindTexture(blank.id);
                blank.setFilter(GL11.GL_NEAREST);
                GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
                blank.uploadTexture(GL11.GL_TEXTURE_2D, 0, 1, 1, buffer);
                OUTPUTS.put(blank, Boolean.TRUE);
            }
            finally
            {
                MemoryUtil.memFree(buffer);
            }
        }

        return blank;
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

    private static float fract(float value)
    {
        return value - (float) Math.floor(value);
    }

    private static float[] hue(float h)
    {
        h = fract(h) * 6F;

        float x = 1F - Math.abs(h % 2F - 1F);

        if (h < 1F) return new float[] {1F, x, 0F};
        if (h < 2F) return new float[] {x, 1F, 0F};
        if (h < 3F) return new float[] {0F, 1F, x};
        if (h < 4F) return new float[] {0F, x, 1F};
        if (h < 5F) return new float[] {x, 0F, 1F};

        return new float[] {1F, 0F, x};
    }

    private static class Key
    {
        private final GlintEffect effect;
        private final int source;

        public Key(GlintEffect effect, int source)
        {
            this.effect = effect;
            this.source = source;
        }

        @Override
        public boolean equals(Object object)
        {
            return object instanceof Key key && key.effect == this.effect && key.source == this.source;
        }

        @Override
        public int hashCode()
        {
            return System.identityHashCode(this.effect) * 31 + this.source;
        }
    }

    private static class Entry
    {
        private int sourceId = -1;
        private int sourceWidth;
        private int sourceHeight;
        private int factor = 1;
        private int outWidth;
        private int outHeight;
        private byte[] source;

        private Link patternLink;
        private int patternId = -1;
        private int patternWidth;
        private int patternHeight;
        private byte[] pattern;

        private Texture output;
        private ByteBuffer buffer;
        private long outputKey = Long.MIN_VALUE;

        public Texture update(GlintEffect effect, Texture texture)
        {
            boolean changed = false;

            if (this.source == null || this.sourceId != texture.id || this.sourceWidth != texture.width || this.sourceHeight != texture.height)
            {
                this.source = read(texture);
                this.sourceId = texture.id;
                this.sourceWidth = texture.width;
                this.sourceHeight = texture.height;
                this.factor = Math.max(1, (int) Math.ceil((double) TARGET_SIZE / Math.max(texture.width, texture.height)));
                this.outWidth = texture.width * this.factor;
                this.outHeight = texture.height * this.factor;
                this.freeBuffer();
                changed = true;
            }

            this.loadPattern(effect);

            float seconds = effect.filmTime.get() ? effect.getTime() : System.nanoTime() / 1_000_000_000F;
            int step = Math.round(seconds * STEPS_PER_SECOND);
            Color color = effect.color.get();

            long key = step;

            key = key * 31L + Float.floatToIntBits(effect.speed.get());
            key = key * 31L + Float.floatToIntBits(effect.scale.get());
            key = key * 31L + Float.floatToIntBits(effect.angle.get());
            key = key * 31L + Float.floatToIntBits(effect.phase.get());
            key = key * 31L + Float.floatToIntBits(effect.strength.get());
            key = key * 31L + (effect.rainbow.get() ? 1 : 0);
            key = key * 31L + Float.floatToIntBits(effect.cycle.get());
            key = key * 31L + color.getARGBColor();
            key = key * 31L + this.patternId;
            key = key * 31L + this.sourceId;

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);

            if (this.output == null)
            {
                this.output = new Texture();
                RenderSystem.bindTexture(this.output.id);
                this.output.setFilter(GL11.GL_LINEAR);
                OUTPUTS.put(this.output, Boolean.TRUE);
                changed = true;
            }

            if (changed || this.outputKey != key)
            {
                this.upload(effect, step / STEPS_PER_SECOND, color);
                this.outputKey = key;
            }

            return this.output;
        }

        private void loadPattern(GlintEffect effect)
        {
            Link wanted = effect.texture.get();

            if (wanted == null || wanted.toString().isEmpty())
            {
                wanted = VANILLA;
            }

            Texture texture = BBSModClient.getTextures().getTexture(wanted);

            if (texture == null || !texture.isValid() || texture == BBSModClient.getTextures().getError() || texture.width <= 0 || texture.height <= 0 || texture.width * texture.height > MAX_TEXELS)
            {
                this.pattern = null;
                this.patternId = -2;
                this.patternLink = null;

                return;
            }

            if (this.pattern == null || !wanted.equals(this.patternLink) || this.patternId != texture.id || this.patternWidth != texture.width || this.patternHeight != texture.height)
            {
                this.pattern = read(texture);
                this.patternLink = wanted;
                this.patternId = texture.id;
                this.patternWidth = texture.width;
                this.patternHeight = texture.height;
            }
        }

        private float patternAt(float u, float v)
        {
            if (this.pattern == null)
            {
                float wave = (float) Math.sin((u * 6.2831853F * 3F) + Math.sin(v * 6.2831853F * 2F) * 1.2F);

                return Math.max(0F, wave * 0.5F + 0.5F);
            }

            float fx = fract(u) * this.patternWidth - 0.5F;
            float fy = fract(v) * this.patternHeight - 0.5F;
            int x0 = (int) Math.floor(fx);
            int y0 = (int) Math.floor(fy);
            float tx = fx - x0;
            float ty = fy - y0;
            float top = this.texel(x0, y0) * (1F - tx) + this.texel(x0 + 1, y0) * tx;
            float bottom = this.texel(x0, y0 + 1) * (1F - tx) + this.texel(x0 + 1, y0 + 1) * tx;

            return top * (1F - ty) + bottom * ty;
        }

        private float texel(int x, int y)
        {
            x = Math.floorMod(x, this.patternWidth);
            y = Math.floorMod(y, this.patternHeight);

            int p = (y * this.patternWidth + x) * 4;
            float r = (this.pattern[p] & 0xFF) / 255F;
            float g = (this.pattern[p + 1] & 0xFF) / 255F;
            float b = (this.pattern[p + 2] & 0xFF) / 255F;
            float a = (this.pattern[p + 3] & 0xFF) / 255F;

            return Math.min(1F, (r * 0.299F + g * 0.587F + b * 0.114F) * 1.6F) * a;
        }

        private void upload(GlintEffect effect, float seconds, Color color)
        {
            int w = this.outWidth;
            int h = this.outHeight;
            int sw = this.sourceWidth;

            if (this.buffer == null)
            {
                this.buffer = MemoryUtil.memAlloc(w * h * 4);
            }

            float scale = Math.max(0.01F, effect.scale.get());
            float radians = (float) Math.toRadians(effect.angle.get());
            float cos = (float) Math.cos(radians);
            float sin = (float) Math.sin(radians);
            float scroll = seconds * effect.speed.get() * 0.2F + effect.phase.get();
            float strength = effect.strength.get();
            float[] tint = effect.rainbow.get() ? hue(seconds * effect.cycle.get() + effect.phase.get()) : new float[] {color.r, color.g, color.b};

            for (int y = 0; y < h; y++)
            {
                for (int x = 0; x < w; x++)
                {
                    int p = (y * w + x) * 4;
                    int sp = ((y / this.factor) * sw + (x / this.factor)) * 4;

                    if ((this.source[sp + 3] & 0xFF) < 26)
                    {
                        this.buffer.put(p, (byte) 0);
                        this.buffer.put(p + 1, (byte) 0);
                        this.buffer.put(p + 2, (byte) 0);
                        this.buffer.put(p + 3, (byte) 0);

                        continue;
                    }

                    float u = (float) x / w * scale;
                    float v = (float) y / h * scale;
                    float ru = u * cos - v * sin + scroll;
                    float rv = u * sin + v * cos;
                    float value = this.patternAt(ru, rv);
                    float alpha = Math.max(0F, Math.min(1F, value * strength));

                    this.buffer.put(p, (byte) Math.round(Math.min(1F, tint[0] * (0.6F + value * 0.8F)) * 255F));
                    this.buffer.put(p + 1, (byte) Math.round(Math.min(1F, tint[1] * (0.6F + value * 0.8F)) * 255F));
                    this.buffer.put(p + 2, (byte) Math.round(Math.min(1F, tint[2] * (0.6F + value * 0.8F)) * 255F));
                    this.buffer.put(p + 3, (byte) Math.round(alpha * 255F));
                }
            }

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(this.output.id);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            this.output.uploadTexture(GL11.GL_TEXTURE_2D, 0, w, h, this.buffer);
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
            this.pattern = null;
        }
    }
}
