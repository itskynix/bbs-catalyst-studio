package mchorse.bbs_mod.utils;

import org.joml.Vector3i;

import java.util.Collection;

public class MathUtils
{
    public static final float PI = (float) Math.PI;

    public static float toRad(float degrees)
    {
        return degrees / 180F * PI;
    }

    public static float toDeg(float rad)
    {
        return rad / PI * 180F;
    }

    public static int clamp(int x, int min, int max)
    {
        return x < min ? min : (x > max ? max : x);
    }

    public static float clamp(float x, float min, float max)
    {
        return x < min ? min : (x > max ? max : x);
    }

    public static double clamp(double x, double min, double max)
    {
        return x < min ? min : (x > max ? max : x);
    }

    public static long clamp(long x, long min, long max)
    {
        return x < min ? min : (x > max ? max : x);
    }

    public static int cycler(int x, Collection collection)
    {
        return cycler(x, 0, collection.size() - 1);
    }

    public static int cycler(int x, int min, int max)
    {
        return x < min ? max : (x > max ? min : x);
    }

    public static float cycler(float x, float min, float max)
    {
        return x < min ? max : (x > max ? min : x);
    }

    public static double cycler(double x, double min, double max)
    {
        return x < min ? max : (x > max ? min : x);
    }

    public static int toChunk(float x, int chunkSize)
    {
        return (int) ((x < 0 ? x - (chunkSize - 1) : x) / chunkSize);
    }

    public static int toChunk(double x, int chunkSize)
    {
        return (int) ((x < 0 ? x - (chunkSize - 1) : x) / chunkSize);
    }

    public static Vector3i toBlock(int i, int w, int h, Vector3i vector)
    {
        int c = i % (w * h);
        int z = i / (w * h);
        int y = c / w;
        int x = c % w;

        return vector.set(x, y, z);
    }

    public static float normalizeDegrees(float angle)
    {
        return normalizeAngle(angle, 180);
    }

    public static float normalizeRadians(float angle)
    {
        return normalizeAngle(angle, PI);
    }

    private static float normalizeAngle(float angle, float halfCircle)
    {
        if (Float.isNaN(angle))
        {
            angle = 0;
        }

        angle %= halfCircle * 2;

        if (angle > halfCircle)
        {
            return -halfCircle + (angle - halfCircle);
        }

        return halfCircle + (angle + halfCircle);
    }

    public static float wrapToCircle(float rad)
    {
        float circle = PI * 2;

        if (rad >= 0)
        {
            return rad % circle;
        }

        float times = (float) Math.ceil(rad / -circle);

        return rad + circle * times;
    }

    public static boolean isInside(double an, double ax, double bn, double bx)
    {
        return an < bx && bn < ax;
    }

}