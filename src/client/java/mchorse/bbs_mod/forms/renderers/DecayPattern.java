package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.forms.forms.DecayForm;

public class DecayPattern
{
    public static class Params
    {
        public int preset;
        public int seed;
        public float progress;
        public float softness;
        public float scale;
        public float depthInset;
        public float opacity;
        public float[] primary = new float[3];
        public float[] edge = new float[3];

        public Params read(DecayForm form)
        {
            this.preset = form.preset.get();
            this.seed = form.seed.get();
            this.progress = Math.max(0F, Math.min(1F, form.decayProgress.get()));
            this.softness = Math.max(0.01F, form.edgeSoftness.get());
            this.scale = Math.max(0.2F, form.noiseScale.get());
            this.depthInset = form.depthInset.get();
            this.opacity = form.opacity.get();

            set(this.primary, form.primaryColor.get());
            set(this.edge, form.edgeColor.get());

            return this;
        }

        private static void set(float[] out, mchorse.bbs_mod.utils.colors.Color color)
        {
            out[0] = color.r;
            out[1] = color.g;
            out[2] = color.b;
        }

        public int fieldSignature()
        {
            return (this.preset * 31 + this.seed) * 31 + Float.floatToIntBits(this.scale);
        }

        public int composeSignature()
        {
            int h = Float.floatToIntBits(this.progress);

            h = h * 31 + Float.floatToIntBits(this.softness);
            h = h * 31 + Float.floatToIntBits(this.depthInset);
            h = h * 31 + Float.floatToIntBits(this.opacity);

            for (int i = 0; i < 3; i++)
            {
                h = h * 31 + Float.floatToIntBits(this.primary[i]);
                h = h * 31 + Float.floatToIntBits(this.edge[i]);
            }

            return h;
        }
    }

    private static int hash(int x, int y, int z, int seed)
    {
        int h = seed * 374761393 + x * 668265263 + y * 1274126177 + z * 1911520717;

        h = (h ^ (h >>> 13)) * 1274126177;
        h ^= h >>> 16;

        return h;
    }

    private static float rnd(int hash)
    {
        return (hash & 0xFFFFFF) / 16777216F;
    }

    private static float smooth(float t)
    {
        t = t < 0F ? 0F : (t > 1F ? 1F : t);

        return t * t * (3F - 2F * t);
    }

    private static float smoothstep(float a, float b, float x)
    {
        return smooth((x - a) / (b - a));
    }

    private static float clamp01(float v)
    {
        return v < 0F ? 0F : (v > 1F ? 1F : v);
    }

    public static float noise(double x, double y, double z, int seed)
    {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        float fx = smooth((float) (x - xi));
        float fy = smooth((float) (y - yi));
        float fz = smooth((float) (z - zi));

        float c000 = rnd(hash(xi, yi, zi, seed));
        float c100 = rnd(hash(xi + 1, yi, zi, seed));
        float c010 = rnd(hash(xi, yi + 1, zi, seed));
        float c110 = rnd(hash(xi + 1, yi + 1, zi, seed));
        float c001 = rnd(hash(xi, yi, zi + 1, seed));
        float c101 = rnd(hash(xi + 1, yi, zi + 1, seed));
        float c011 = rnd(hash(xi, yi + 1, zi + 1, seed));
        float c111 = rnd(hash(xi + 1, yi + 1, zi + 1, seed));

        float x00 = c000 + (c100 - c000) * fx;
        float x10 = c010 + (c110 - c010) * fx;
        float x01 = c001 + (c101 - c001) * fx;
        float x11 = c011 + (c111 - c011) * fx;
        float y0 = x00 + (x10 - x00) * fy;
        float y1 = x01 + (x11 - x01) * fy;

        return y0 + (y1 - y0) * fz;
    }

    public static float fbm(double x, double y, double z, int seed)
    {
        float v = noise(x, y, z, seed) * 0.5F + noise(x * 2.03, y * 2.03, z * 2.03, seed + 17) * 0.3F + noise(x * 4.1, y * 4.1, z * 4.1, seed + 41) * 0.2F;

        return clamp01((v - 0.5F) * 1.7F + 0.5F);
    }

    public static void voronoi(double x, double y, double z, int seed, float[] out)
    {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        float f1 = 8F;
        float f2 = 8F;

        for (int dx = -1; dx <= 1; dx++)
        {
            for (int dy = -1; dy <= 1; dy++)
            {
                for (int dz = -1; dz <= 1; dz++)
                {
                    int cx = xi + dx;
                    int cy = yi + dy;
                    int cz = zi + dz;
                    double ex = cx + rnd(hash(cx, cy, cz, seed)) - x;
                    double ey = cy + rnd(hash(cx, cy, cz, seed + 101)) - y;
                    double ez = cz + rnd(hash(cx, cy, cz, seed + 202)) - z;
                    float d = (float) Math.sqrt(ex * ex + ey * ey + ez * ez);

                    if (d < f1)
                    {
                        f2 = f1;
                        f1 = d;
                    }
                    else if (d < f2)
                    {
                        f2 = d;
                    }
                }
            }
        }

        out[0] = f1;
        out[1] = f2;
    }

    public static void field(Params p, double x, double y, double z, float y01, float radial, float[] f, float[] scratch)
    {
        double s = p.scale;

        f[2] = 0F;
        f[3] = 0F;

        if (p.preset == DecayForm.PRESET_CRACKS)
        {
            double warp = 0.35 / s * 2.0;
            double wx = x + (noise(x * s * 1.3, y * s * 1.3, z * s * 1.3, p.seed + 61) - 0.5) * warp;
            double wy = y + (noise(x * s * 1.3, y * s * 1.3, z * s * 1.3, p.seed + 62) - 0.5) * warp;
            double wz = z + (noise(x * s * 1.3, y * s * 1.3, z * s * 1.3, p.seed + 63) - 0.5) * warp;

            voronoi(wx * s, wy * s, wz * s, p.seed, scratch);
            f[1] = (scratch[1] - scratch[0]) / (float) s;

            voronoi(wx * s * 2.6, wy * s * 2.6, wz * s * 2.6, p.seed + 313, scratch);
            f[2] = (scratch[1] - scratch[0]) / (float) (s * 2.6);

            f[0] = clamp01(radial * 0.7F + fbm(x * s * 0.8, y * s * 0.8, z * s * 0.8, p.seed + 7) * 0.3F);

            return;
        }

        float value;
        float time;
        float shade;

        switch (p.preset)
        {
            case DecayForm.PRESET_RUST:
            {
                value = fbm(x * s * 1.1, y * s * 1.1, z * s * 1.1, p.seed) * 0.78F + noise(x * s * 6.0, y * s * 6.0, z * s * 6.0, p.seed + 5) * 0.22F;
                time = (1F - value) * 0.7F + radial * 0.3F;
                shade = noise(x * s * 9.0, y * s * 9.0, z * s * 9.0, p.seed + 9);

                break;
            }
            case DecayForm.PRESET_MOSS:
            {
                value = fbm(x * s * 0.9, y * s * 0.9, z * s * 0.9, p.seed) * 0.65F + noise(x * s * 3.5, y * s * 3.5, z * s * 3.5, p.seed + 5) * 0.35F;
                value += (rnd(hash((int) Math.floor(x * 16.0), (int) Math.floor(y * 16.0), (int) Math.floor(z * 16.0), p.seed + 3)) - 0.5F) * 0.14F;
                time = (1F - value) * 0.6F + radial * 0.2F + y01 * 0.2F;
                shade = noise(x * s * 7.0, y * s * 7.0, z * s * 7.0, p.seed + 9);

                break;
            }
            case DecayForm.PRESET_STAIN:
            {
                value = fbm(x * s * 1.5, y * s * 0.32, z * s * 1.5, p.seed);
                time = (1F - value) * 0.65F + radial * 0.15F + (1F - y01) * 0.2F;
                shade = noise(x * s * 4.0, y * s * 1.2, z * s * 4.0, p.seed + 9);

                break;
            }
            default:
            {
                value = fbm(x * s, y * s, z * s, p.seed);
                time = (1F - value) * 0.7F + radial * 0.3F;
                shade = 0.5F;

                break;
            }
        }

        f[0] = clamp01(time);
        f[1] = shade;
    }

    public static void compose(Params p, float[] f, float[] out)
    {
        out[3] = 0F;

        float progress = p.progress;
        float soft = p.softness;

        if (progress <= 0.0005F)
        {
            return;
        }

        if (p.preset == DecayForm.PRESET_CRACKS)
        {
            float gate = smooth((progress * (1F + soft) - f[0]) / soft);

            if (gate <= 0.002F)
            {
                return;
            }

            float width = 0.03F + 0.03F * progress;
            float core = (1F - smoothstep(width * 0.5F, width, f[1])) * gate;
            float branchGate = smoothstep(f[0] * 0.5F + 0.3F, f[0] * 0.5F + 0.5F, progress);
            float branch = (1F - smoothstep(width * 0.25F, width * 0.55F, f[2])) * branchGate * gate;

            core = Math.max(core, branch * 0.85F);

            float haloWidth = width * (2.4F + p.depthInset * 18F);
            float halo = (1F - smoothstep(width, haloWidth, f[1])) * gate * (0.32F + p.depthInset * 2F);
            float alpha = Math.min(1F, core + halo * (1F - core));

            if (alpha <= 0.002F)
            {
                return;
            }

            float dark = Math.max(0F, 1F - p.depthInset * 4F);
            float haloDark = Math.max(0.2F, 1F - p.depthInset * 2.5F);

            for (int i = 0; i < 3; i++)
            {
                out[i] = (p.primary[i] * dark * core + p.edge[i] * haloDark * halo * (1F - core)) / alpha;
            }

            out[3] = alpha * p.opacity;

            return;
        }

        float u = (progress * (1F + 2.2F * soft) - f[0]) / soft;
        float alpha = smooth(u);

        if (alpha <= 0.002F)
        {
            return;
        }

        float body = smoothstep(0.3F, 2.2F, u);

        if (p.preset == DecayForm.PRESET_CUSTOM)
        {
            out[0] = 0.8F + body * 0.2F;
            out[1] = out[0];
            out[2] = out[0];
        }
        else
        {
            float mottle = 0.8F + f[1] * 0.4F;

            for (int i = 0; i < 3; i++)
            {
                out[i] = Math.min(2F, (p.edge[i] + (p.primary[i] - p.edge[i]) * body) * mottle);
            }
        }

        out[3] = alpha * p.opacity;
    }

    public static void sample(Params p, double x, double y, double z, float y01, float radial, float[] out, float[] scratch)
    {
        float[] f = new float[4];

        field(p, x, y, z, y01, radial, f, scratch);
        compose(p, f, out);
    }
}
