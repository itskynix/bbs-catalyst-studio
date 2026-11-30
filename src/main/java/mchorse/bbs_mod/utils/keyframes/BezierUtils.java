package mchorse.bbs_mod.utils.keyframes;

public class BezierUtils
{
    public static double get(double aValue, double bValue, float aTick, float bTick, float aRx, float aRy, float bLx, float bLy, float x)
    {
        return CubicBezierSolver.value(aValue, bValue, aTick, bTick, aRx, aRy, bLx, bLy, x);
    }
}
