package mchorse.bbs_mod.particles.vfx.runtime;

public final class VfxNoise
{
    private VfxNoise()
    {}

    private static float hash(int x, int y, int z)
    {
        int n = x * 374761393 + y * 668265263 + z * 2147483647;

        n = (n ^ (n >> 13)) * 1274126177;
        n = n ^ (n >> 16);

        return ((n & 0x7FFFFFFF) / (float) 0x7FFFFFFF) * 2.0F - 1.0F;
    }

    private static float fade(float t)
    {
        return t * t * t * (t * (t * 6.0F - 15.0F) + 10.0F);
    }

    private static float lerp(float a, float b, float t)
    {
        return a + (b - a) * t;
    }

    public static float noise3D(float x, float y, float z)
    {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);

        float xf = fade(x - xi);
        float yf = fade(y - yi);
        float zf = fade(z - zi);

        float n000 = hash(xi, yi, zi);
        float n100 = hash(xi + 1, yi, zi);
        float n010 = hash(xi, yi + 1, zi);
        float n110 = hash(xi + 1, yi + 1, zi);
        float n001 = hash(xi, yi, zi + 1);
        float n101 = hash(xi + 1, yi, zi + 1);
        float n011 = hash(xi, yi + 1, zi + 1);
        float n111 = hash(xi + 1, yi + 1, zi + 1);

        float nx00 = lerp(n000, n100, xf);
        float nx10 = lerp(n010, n110, xf);
        float nx01 = lerp(n001, n101, xf);
        float nx11 = lerp(n011, n111, xf);

        float nxy0 = lerp(nx00, nx10, yf);
        float nxy1 = lerp(nx01, nx11, yf);

        return lerp(nxy0, nxy1, zf);
    }

    public static void curlNoise(float x, float y, float z, float time, float[] out3)
    {
        final float eps = 0.1F;
        final float inv2Eps = 1.0F / (2.0F * eps);
        float yt = y + time;

        float dPzDy = (noise3D(x + 31.4F, yt + eps, z + 17.2F) - noise3D(x + 31.4F, yt - eps, z + 17.2F)) * inv2Eps;
        float dPyDz = (noise3D(x + 12.7F, yt + 53.1F, z + eps) - noise3D(x + 12.7F, yt + 53.1F, z - eps)) * inv2Eps;

        float dPxDz = (noise3D(x, yt, z + eps) - noise3D(x, yt, z - eps)) * inv2Eps;
        float dPzDx = (noise3D(x + 31.4F + eps, yt, z + 17.2F) - noise3D(x + 31.4F - eps, yt, z + 17.2F)) * inv2Eps;

        float dPyDx = (noise3D(x + 12.7F + eps, yt + 53.1F, z) - noise3D(x + 12.7F - eps, yt + 53.1F, z)) * inv2Eps;
        float dPxDy = (noise3D(x, yt + eps, z) - noise3D(x, yt - eps, z)) * inv2Eps;

        out3[0] = dPzDy - dPyDz;
        out3[1] = dPxDz - dPzDx;
        out3[2] = dPyDx - dPxDy;
    }
}
