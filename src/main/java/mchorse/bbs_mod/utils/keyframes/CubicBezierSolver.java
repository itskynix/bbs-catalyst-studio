package mchorse.bbs_mod.utils.keyframes;

public final class CubicBezierSolver
{
    private static final int MAX_ITERATIONS = 64;
    private static final double TOLERANCE = 1.0e-12;
    private static final double MIN_SLOPE = 1.0e-9;

    private CubicBezierSolver()
    {}

    public static double solveT(double x1, double x2, double x)
    {
        if (!(x > 0D)) return 0D;
        if (x >= 1D) return 1D;

        x1 = clamp01(x1);
        x2 = clamp01(x2);

        double lo = 0D;
        double hi = 1D;
        double t = x;

        for (int i = 0; i < MAX_ITERATIONS; i++)
        {
            double error = bezier(0D, x1, x2, 1D, t) - x;

            if (Math.abs(error) < TOLERANCE)
            {
                return t;
            }

            if (error < 0D) lo = t;
            else hi = t;

            double slope = derivative(0D, x1, x2, 1D, t);
            double next = Math.abs(slope) > MIN_SLOPE ? t - error / slope : Double.NaN;

            if (!(next > lo && next < hi))
            {
                next = 0.5D * (lo + hi);
            }

            if (hi - lo < TOLERANCE)
            {
                return next;
            }

            t = next;
        }

        return t;
    }

    public static double value(double aValue, double bValue, double aTick, double bTick, double aRx, double aRy, double bLx, double bLy, double x)
    {
        if (x <= 0D) return aValue;
        if (x >= 1D) return bValue;

        double w = bTick - aTick;

        if (!(w > 0D)) return aValue;

        double t = solveT(aRx / w, (w - bLx) / w, x);

        return bezier(aValue, aValue + aRy, bValue + bLy, bValue, t);
    }

    public static double bezier(double p0, double p1, double p2, double p3, double t)
    {
        double u = 1D - t;

        return u * u * u * p0 + 3D * u * u * t * p1 + 3D * u * t * t * p2 + t * t * t * p3;
    }

    public static double derivative(double p0, double p1, double p2, double p3, double t)
    {
        double u = 1D - t;

        return 3D * u * u * (p1 - p0) + 6D * u * t * (p2 - p1) + 3D * t * t * (p3 - p2);
    }

    private static double clamp01(double value)
    {
        return value < 0D ? 0D : Math.min(value, 1D);
    }
}
