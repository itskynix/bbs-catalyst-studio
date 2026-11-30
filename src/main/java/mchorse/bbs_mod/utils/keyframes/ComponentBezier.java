package mchorse.bbs_mod.utils.keyframes;

import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Vector3f;

public final class ComponentBezier
{
    public static final String[] KEYS = {"p.x", "p.y", "p.z", "r.x", "r.y", "r.z", "s.x", "s.y", "s.z"};

    private ComponentBezier()
    {}

    public static boolean any(Keyframe<?> a, Keyframe<?> b)
    {
        return a.hasComponentHandles() || b.hasComponentHandles();
    }

    public static void apply(Transform out, String prefix, Transform av, Transform bv, Keyframe<?> a, Keyframe<?> b, float x)
    {
        for (int i = 0; i < KEYS.length; i++)
        {
            float[] ha = a.getComponentHandle(prefix + KEYS[i]);
            float[] hb = b.getComponentHandle(prefix + KEYS[i]);

            if (ha == null && hb == null)
            {
                continue;
            }

            boolean rotation = i >= 3 && i < 6;

            if (rotation && out.rotationMode != Transform.RotationMode.EULER)
            {
                continue;
            }

            double aRx = ha != null ? ha[2] : a.rx;
            double aRy = ha != null ? ha[3] : 0D;
            double bLx = hb != null ? hb[0] : b.lx;
            double bLy = hb != null ? hb[1] : 0D;
            double value = CubicBezierSolver.value(get(av, i), get(bv, i), a.getTick(), b.getTick(), aRx, aRy, bLx, bLy, x);

            set(out, i, (float) value);
        }
    }

    public static int index(String key)
    {
        String name = key.substring(key.lastIndexOf('/') + 1);

        for (int i = 0; i < KEYS.length; i++)
        {
            if (KEYS[i].equals(name))
            {
                return i;
            }
        }

        return -1;
    }

    public static String bone(String key)
    {
        int slash = key.lastIndexOf('/');

        return slash < 0 ? "" : key.substring(0, slash);
    }

    public static double unit(int component)
    {
        return component >= 3 && component < 6 ? 180D / Math.PI : 1D;
    }

    private static Vector3f vector(Transform transform, int component)
    {
        return component < 3 ? transform.translate : component < 6 ? transform.rotate : transform.scale;
    }

    public static float get(Transform transform, int component)
    {
        Vector3f vector = vector(transform, component);

        return switch (component % 3)
        {
            case 0 -> vector.x;
            case 1 -> vector.y;
            default -> vector.z;
        };
    }

    public static void set(Transform transform, int component, float value)
    {
        Vector3f vector = vector(transform, component);

        switch (component % 3)
        {
            case 0 -> vector.x = value;
            case 1 -> vector.y = value;
            default -> vector.z = value;
        }
    }
}
