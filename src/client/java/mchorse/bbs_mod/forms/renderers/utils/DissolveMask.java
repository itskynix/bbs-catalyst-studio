package mchorse.bbs_mod.forms.renderers.utils;

import com.mojang.blaze3d.systems.RenderSystem;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelData;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.data.model.ModelMesh;
import mchorse.bbs_mod.cubic.data.model.ModelQuad;
import mchorse.bbs_mod.cubic.data.model.ModelVertex;
import mchorse.bbs_mod.forms.forms.utils.FormFxValues;
import mchorse.bbs_mod.graphics.texture.Texture;
import mchorse.bbs_mod.utils.colors.Color;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.BoneMask;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public final class DissolveMask
{
    private static final int MAX_ENTRIES = 8;
    private static final int MAX_TEXELS = 2048 * 2048;
    private static final int MAX_SCALE = 16;
    private static final long MAX_OUTPUT = 1024L * 1024L;

    private static final Map<Model, Map<String, TexelMap>> MAPS = new WeakHashMap<>();
    private static final Map<Key, Entry> ENTRIES = new LinkedHashMap<>(16, 0.75F, true);
    private static final Map<Texture, Boolean> OUTPUTS = Collections.synchronizedMap(new IdentityHashMap<>());

    private DissolveMask()
    {}

    public static boolean supports(ModelInstance model)
    {
        return model != null && model.model instanceof Model;
    }

    public static Texture apply(Object owner, ModelInstance instance, FormFxValues fx, Texture texture, String material, float minY, float height)
    {
        if (texture == null || !texture.isValid() || OUTPUTS.containsKey(texture) || !supports(instance))
        {
            return texture;
        }

        if (texture.width <= 0 || texture.height <= 0 || texture.width * texture.height > MAX_TEXELS)
        {
            return texture;
        }

        try
        {
            String filter = material == null || instance.materials.size() <= 1 ? null : material;
            Key key = new Key(owner, texture, filter);
            Entry entry = ENTRIES.get(key);

            if (entry == null || entry.sourceId != texture.id || entry.width != texture.width || entry.height != texture.height)
            {
                if (entry != null)
                {
                    entry.delete();
                }

                int scale = scaleFor(texture.width, texture.height);

                entry = new Entry(texture, scale, texelMap((Model) instance.model, filter, texture.width * scale, texture.height * scale));
                ENTRIES.put(key, entry);
                trim();
            }

            return entry.update(fx, minY, height);
        }
        catch (Throwable e)
        {
            return texture;
        }
    }

    public static float[] axisField(ModelInstance instance, Texture texture, String material, int direction)
    {
        if (texture == null || !texture.isValid() || !supports(instance) || texture.width <= 0 || texture.height <= 0 || texture.width * texture.height > MAX_TEXELS)
        {
            return null;
        }

        String filter = material == null || instance.materials.size() <= 1 ? null : material;
        TexelMap map = texelMap((Model) instance.model, filter, texture.width, texture.height);
        float[] axis = direction < 2 ? map.y : map.x;
        float[] values = new float[texture.width * texture.height];
        float min = Float.MAX_VALUE;
        float max = -Float.MAX_VALUE;

        java.util.Arrays.fill(values, Float.NaN);

        for (int i : map.coveredIndices())
        {
            min = Math.min(min, axis[i]);
            max = Math.max(max, axis[i]);
        }

        float span = Math.max(max - min, 0.0001F);

        for (int i : map.coveredIndices())
        {
            float v = (axis[i] - min) / span;

            values[i] = direction == 1 || direction == 3 ? 1F - v : v;
        }

        return values;
    }

    private static int scaleFor(int width, int height)
    {
        int scale = 1;

        while (scale < MAX_SCALE && (long) width * height * (scale * 2L) * (scale * 2L) <= MAX_OUTPUT)
        {
            scale *= 2;
        }

        return scale;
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

    private static TexelMap texelMap(Model model, String material, int width, int height)
    {
        Map<String, TexelMap> maps = MAPS.computeIfAbsent(model, (k) -> new LinkedHashMap<>());
        String key = (material == null ? "*" : material) + "@" + width + "x" + height;

        return maps.computeIfAbsent(key, (k) -> TexelMap.build(model, material, width, height));
    }

    private static float fract(float x)
    {
        return x - (float) Math.floor(x);
    }

    private static float hash31(float x, float y, float z)
    {
        x = fract(x * 0.1031F);
        y = fract(y * 0.1031F);
        z = fract(z * 0.1031F);

        float d = x * (z + 31.32F) + y * (y + 31.32F) + z * (x + 31.32F);

        x += d;
        y += d;
        z += d;

        return fract((x + y) * z);
    }

    private static float vnoise(float x, float y, float z)
    {
        float ix = (float) Math.floor(x);
        float iy = (float) Math.floor(y);
        float iz = (float) Math.floor(z);
        float fx = x - ix;
        float fy = y - iy;
        float fz = z - iz;

        fx = fx * fx * (3F - 2F * fx);
        fy = fy * fy * (3F - 2F * fy);
        fz = fz * fz * (3F - 2F * fz);

        float a = mix(hash31(ix, iy, iz), hash31(ix + 1F, iy, iz), fx);
        float b = mix(hash31(ix, iy + 1F, iz), hash31(ix + 1F, iy + 1F, iz), fx);
        float c = mix(hash31(ix, iy, iz + 1F), hash31(ix + 1F, iy, iz + 1F), fx);
        float d = mix(hash31(ix, iy + 1F, iz + 1F), hash31(ix + 1F, iy + 1F, iz + 1F), fx);

        return mix(mix(a, b, fy), mix(c, d, fy), fz);
    }

    private static float fbm3(float x, float y, float z)
    {
        return vnoise(x, y, z) * 0.55F
            + vnoise(x * 2.1F + 17F, y * 2.1F + 17F, z * 2.1F + 17F) * 0.3F
            + vnoise(x * 4.3F + 3F, y * 4.3F + 3F, z * 4.3F + 3F) * 0.15F;
    }

    private static float mix(float a, float b, float t)
    {
        return a + (b - a) * t;
    }

    private record Key(Object owner, Texture texture, String material)
    {
        @Override
        public boolean equals(Object obj)
        {
            return obj instanceof Key key && key.owner == this.owner && key.texture == this.texture && Objects.equals(key.material, this.material);
        }

        @Override
        public int hashCode()
        {
            return (System.identityHashCode(this.owner) * 31 + System.identityHashCode(this.texture)) * 31 + Objects.hashCode(this.material);
        }
    }

    private static class Entry
    {
        private final int sourceId;
        private final int width;
        private final int height;
        private final int scale;
        private final int filter;
        private final TexelMap map;

        private byte[] source;
        private float[] values;
        private long valuesKey = Long.MIN_VALUE;
        private long outputKey = Long.MIN_VALUE;
        private Texture output;
        private ByteBuffer buffer;

        public Entry(Texture texture, int scale, TexelMap map)
        {
            this.sourceId = texture.id;
            this.width = texture.width;
            this.height = texture.height;
            this.scale = scale;
            this.filter = texture.getFilter() == GL11.GL_LINEAR ? GL11.GL_LINEAR : GL11.GL_NEAREST;
            this.map = map;
            this.source = read(texture);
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

        private int sourceOffset(int index)
        {
            int px = (index % this.map.width) / this.scale;
            int py = (index / this.map.width) / this.scale;

            return (py * this.width + px) * 4;
        }

        public Texture update(FormFxValues fx, float minY, float height)
        {
            int mode = fx.dissolveMode.get();
            float progress = fx.dissolveProgress.get();
            float edge = fx.dissolveEdge.get();
            Color burn = fx.dissolveBurnColor.get();
            BoneMask bones = fx.dissolveBones.get();
            long valuesKey = ((long) mode * 31L + Float.floatToIntBits(minY)) * 31L + Float.floatToIntBits(height);
            long outputKey = valuesKey;

            outputKey = outputKey * 31L + Float.floatToIntBits(progress);
            outputKey = outputKey * 31L + Float.floatToIntBits(edge);
            outputKey = outputKey * 31L + burn.getARGBColor();
            outputKey = outputKey * 31L + bones.contentHash();

            if (this.values == null || this.valuesKey != valuesKey)
            {
                this.values = this.computeValues(mode, minY, height);
                this.valuesKey = valuesKey;
                this.outputKey = Long.MIN_VALUE;
            }

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);

            if (this.output == null)
            {
                this.output = new Texture();
                RenderSystem.bindTexture(this.output.id);
                this.output.setFilter(this.filter);
                OUTPUTS.put(this.output, Boolean.TRUE);
                this.outputKey = Long.MIN_VALUE;
            }

            if (this.outputKey != outputKey)
            {
                this.upload(progress, edge, burn, bones);
                this.outputKey = outputKey;
            }

            return this.output;
        }

        private float[] computeValues(int mode, float minY, float height)
        {
            TexelMap map = this.map;
            float[] values = new float[map.covered.length];
            float scale = 3F / Math.max(height, 0.01F);

            for (int i : map.coveredIndices())
            {
                float x = map.x[i];
                float y = map.y[i];
                float z = map.z[i];
                float value;

                if (mode == FormFxValues.DISSOLVE_LUMA)
                {
                    int p = this.sourceOffset(i);
                    float r = (this.source[p] & 0xFF) / 255F;
                    float g = (this.source[p + 1] & 0xFF) / 255F;
                    float b = (this.source[p + 2] & 0xFF) / 255F;
                    float luma = r * 0.299F + g * 0.587F + b * 0.114F;

                    value = (1F - luma) * 0.7F + fbm3(x * scale, y * scale, z * scale) * 0.3F;
                }
                else if (mode == FormFxValues.DISSOLVE_PERLIN)
                {
                    value = (fbm3(x * scale, y * scale, z * scale) - 0.2F) / 0.6F;
                }
                else
                {
                    value = 1F - (y - minY) / Math.max(height, 0.0001F);
                }

                values[i] = Math.max(0F, Math.min(value, 0.999F));
            }

            return values;
        }

        private void fillBuffer()
        {
            int outW = this.map.width;
            int outH = this.map.height;
            byte[] row = new byte[outW * 4];

            this.buffer = MemoryUtil.memAlloc(outW * outH * 4);

            for (int py = 0; py < outH; py++)
            {
                int sourceRow = (py / this.scale) * this.width * 4;

                for (int px = 0; px < outW; px++)
                {
                    System.arraycopy(this.source, sourceRow + (px / this.scale) * 4, row, px * 4, 4);
                }

                this.buffer.put(py * outW * 4, row);
            }
        }

        private void upload(float progress, float edge, Color burn, BoneMask bones)
        {
            TexelMap map = this.map;
            boolean[] picked = new boolean[map.groups.size()];
            float threshold = progress * (1F + edge);
            byte burnR = (byte) Math.round(burn.r * 255F);
            byte burnG = (byte) Math.round(burn.g * 255F);
            byte burnB = (byte) Math.round(burn.b * 255F);

            for (int i = 0; i < picked.length; i++)
            {
                picked[i] = bones.affects(map.groups.get(i));
            }

            if (this.buffer == null)
            {
                this.fillBuffer();
            }

            for (int i : map.coveredIndices())
            {
                int p = i * 4;
                int s = this.sourceOffset(i);
                float value = this.values[i];
                boolean active = progress > 0F && picked[map.owner[i]];

                if (active && value < threshold - edge)
                {
                    this.buffer.put(p, this.source[s]);
                    this.buffer.put(p + 1, this.source[s + 1]);
                    this.buffer.put(p + 2, this.source[s + 2]);
                    this.buffer.put(p + 3, (byte) 0);
                }
                else if (active && value < threshold)
                {
                    this.buffer.put(p, burnR);
                    this.buffer.put(p + 1, burnG);
                    this.buffer.put(p + 2, burnB);
                    this.buffer.put(p + 3, this.source[s + 3]);
                }
                else
                {
                    this.buffer.put(p, this.source[s]);
                    this.buffer.put(p + 1, this.source[s + 1]);
                    this.buffer.put(p + 2, this.source[s + 2]);
                    this.buffer.put(p + 3, this.source[s + 3]);
                }
            }

            RenderSystem.activeTexture(GL13.GL_TEXTURE0);
            RenderSystem.bindTexture(this.output.id);
            GL11.glPixelStorei(GL11.GL_UNPACK_ALIGNMENT, 1);
            this.output.uploadTexture(GL11.GL_TEXTURE_2D, 0, map.width, map.height, this.buffer);
        }

        public void delete()
        {
            if (this.output != null)
            {
                OUTPUTS.remove(this.output);
                this.output.delete();
                this.output = null;
            }

            if (this.buffer != null)
            {
                MemoryUtil.memFree(this.buffer);
                this.buffer = null;
            }

            this.source = null;
        }
    }

    private static class TexelMap
    {
        private final int width;
        private final int height;
        private final boolean[] covered;
        private final float[] x;
        private final float[] y;
        private final float[] z;
        private final int[] owner;
        private final List<String> groups = new ArrayList<>();

        private int[] indices;

        private TexelMap(int width, int height)
        {
            int count = width * height;

            this.width = width;
            this.height = height;
            this.covered = new boolean[count];
            this.x = new float[count];
            this.y = new float[count];
            this.z = new float[count];
            this.owner = new int[count];
        }

        public static TexelMap build(Model model, String material, int width, int height)
        {
            TexelMap map = new TexelMap(width, height);

            for (ModelGroup group : model.topGroups)
            {
                map.walk(group, new Matrix4f(), material);
            }

            return map;
        }

        public int[] coveredIndices()
        {
            if (this.indices == null)
            {
                int count = 0;

                for (boolean c : this.covered)
                {
                    count += c ? 1 : 0;
                }

                int[] indices = new int[count];
                int j = 0;

                for (int i = 0; i < this.covered.length; i++)
                {
                    if (this.covered[i])
                    {
                        indices[j++] = i;
                    }
                }

                this.indices = indices;
            }

            return this.indices;
        }

        private void walk(ModelGroup group, Matrix4f parent, String material)
        {
            Matrix4f matrix = new Matrix4f(parent);
            Vector3f pivot = group.initial.translate;
            Vector3f scale = group.initial.scale;
            int index = this.groups.size();

            this.groups.add(group.id);

            matrix.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);
            matrix.rotate(Matrices.toLocalRotationZYXDegrees(group.initial.rotate));
            matrix.scale(scale.x, scale.y, scale.z);
            matrix.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);

            for (ModelCube cube : group.cubes)
            {
                if (material != null && !material.equals(cube.material == null ? "" : cube.material))
                {
                    continue;
                }

                Matrix4f local = local(matrix, cube.pivot, cube.rotate);

                for (ModelQuad quad : cube.quads)
                {
                    List<ModelVertex> v = quad.vertices;

                    if (v.size() < 3)
                    {
                        continue;
                    }

                    this.triangle(local, index, v.get(0).vertex, v.get(0).uv, v.get(1).vertex, v.get(1).uv, v.get(2).vertex, v.get(2).uv);

                    if (v.size() == 4)
                    {
                        this.triangle(local, index, v.get(0).vertex, v.get(0).uv, v.get(2).vertex, v.get(2).uv, v.get(3).vertex, v.get(3).uv);
                    }
                }
            }

            for (ModelMesh mesh : group.meshes)
            {
                if (material != null && !material.equals(mesh.material == null ? "" : mesh.material))
                {
                    continue;
                }

                Matrix4f local = local(matrix, mesh.origin, mesh.rotate);
                ModelData data = mesh.baseData;

                for (int i = 0, c = Math.min(data.vertices.size(), data.uvs.size()) / 3; i < c; i++)
                {
                    this.triangle(local, index,
                        data.vertices.get(i * 3), data.uvs.get(i * 3),
                        data.vertices.get(i * 3 + 1), data.uvs.get(i * 3 + 1),
                        data.vertices.get(i * 3 + 2), data.uvs.get(i * 3 + 2));
                }
            }

            for (ModelGroup child : group.children)
            {
                this.walk(child, matrix, material);
            }
        }

        private static Matrix4f local(Matrix4f matrix, Vector3f pivot, Vector3f rotate)
        {
            Matrix4f local = new Matrix4f(matrix);

            local.translate(pivot.x / 16F, pivot.y / 16F, pivot.z / 16F);
            local.rotateZ((float) Math.toRadians(rotate.z));
            local.rotateY((float) Math.toRadians(rotate.y));
            local.rotateX((float) Math.toRadians(rotate.x));
            local.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);

            return local;
        }

        private void triangle(Matrix4f matrix, int owner, Vector3f p1, Vector2f t1, Vector3f p2, Vector2f t2, Vector3f p3, Vector2f t3)
        {
            Vector3f a = matrix.transformPosition(p1, new Vector3f());
            Vector3f b = matrix.transformPosition(p2, new Vector3f());
            Vector3f c = matrix.transformPosition(p3, new Vector3f());
            float ax = t1.x * this.width;
            float ay = t1.y * this.height;
            float bx = t2.x * this.width;
            float by = t2.y * this.height;
            float cx = t3.x * this.width;
            float cy = t3.y * this.height;
            float area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax);

            if (Math.abs(area) < 1.0E-6F)
            {
                return;
            }

            int minX = Math.max(0, (int) Math.floor(Math.min(ax, Math.min(bx, cx))));
            int maxX = Math.min(this.width - 1, (int) Math.ceil(Math.max(ax, Math.max(bx, cx))));
            int minY = Math.max(0, (int) Math.floor(Math.min(ay, Math.min(by, cy))));
            int maxY = Math.min(this.height - 1, (int) Math.ceil(Math.max(ay, Math.max(by, cy))));
            float eps = -1.0E-4F;

            for (int py = minY; py <= maxY; py++)
            {
                for (int px = minX; px <= maxX; px++)
                {
                    float sx = px + 0.5F;
                    float sy = py + 0.5F;
                    float w0 = ((bx - sx) * (cy - sy) - (by - sy) * (cx - sx)) / area;
                    float w1 = ((cx - sx) * (ay - sy) - (cy - sy) * (ax - sx)) / area;
                    float w2 = 1F - w0 - w1;

                    if (w0 < eps || w1 < eps || w2 < eps)
                    {
                        continue;
                    }

                    int i = py * this.width + px;

                    this.covered[i] = true;
                    this.owner[i] = owner;
                    this.x[i] = a.x * w0 + b.x * w1 + c.x * w2;
                    this.y[i] = a.y * w0 + b.y * w1 + c.y * w2;
                    this.z[i] = a.z * w0 + b.z * w1 + c.z * w2;
                }
            }
        }
    }
}
