package org.qualet.irl.light;

import net.minecraft.util.math.Vec3d;
import org.joml.Vector3f;
import org.joml.Vector4f;

public final class LightMath
{
    private static final float DEGENERATE = 1e-4F;

    private LightMath()
    {}

    public static float coneCosHalf(float deg)
    {
        return (float) Math.cos(Math.toRadians(deg * 0.5F));
    }

    public static Cone cone(float outerDeg, float innerDeg)
    {
        float outer = coneCosHalf(outerDeg);
        float inner = coneCosHalf(Math.min(innerDeg, outerDeg));
        return new Cone(outer, inner);
    }

    public record Cone(float cosOuter, float cosInner)
    {}

    public static Vector4f normalizeDir(float x, float y, float z, float fx, float fy, float fz, Vector4f out)
    {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len > DEGENERATE)
        {
            out.x = x / len;
            out.y = y / len;
            out.z = z / len;
        }
        else
        {
            out.x = fx;
            out.y = fy;
            out.z = fz;
        }
        return out;
    }

    public static Vector3f normalizeDir(float x, float y, float z, float fx, float fy, float fz, Vector3f out)
    {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len > DEGENERATE)
        {
            out.set(x / len, y / len, z / len);
        }
        else
        {
            out.set(fx, fy, fz);
        }
        return out;
    }

    public static float[] normalizeDir(float x, float y, float z, float fx, float fy, float fz, float[] out)
    {
        float len = (float) Math.sqrt(x * x + y * y + z * z);
        if (len > DEGENERATE)
        {
            out[0] = x / len;
            out[1] = y / len;
            out[2] = z / len;
        }
        else
        {
            out[0] = fx;
            out[1] = fy;
            out[2] = fz;
        }
        return out;
    }

    public static Vec3d normalizeDir(double x, double y, double z, double fx, double fy, double fz)
    {
        double len = Math.sqrt(x * x + y * y + z * z);
        if (len > DEGENERATE)
        {
            return new Vec3d(x / len, y / len, z / len);
        }
        return new Vec3d(fx, fy, fz);
    }
}
