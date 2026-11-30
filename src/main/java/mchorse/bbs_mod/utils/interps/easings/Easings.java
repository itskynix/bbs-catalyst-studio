package mchorse.bbs_mod.utils.interps.easings;

public class Easings
{
    public static final IEasing CONST = (args, x) -> 0;
    public static final IEasing LINEAR = (args, x) -> x;
    public static final IEasing QUADRATIC = (args, x) -> x * x;
    public static final IEasing CUBIC = (args, x) -> x * x * x;
    public static final IEasing QUARTIC = (args, x) -> x * x * x * x;
    public static final IEasing QUINTIC = (args, x) -> x * x * x * x * x;
    public static final IEasing EXP = (args, x) -> (Math.pow(2D, 10D * (x - 1D)) - 0.001D) / 0.999D;
    public static final IEasing BACK = (args, x) ->
    {
        final double c1 = 1.70158D + args.v1;
        final double c3 = c1 + 1;

        return c3 * x * x * x - c1 * x * x;
    };
    public static final IEasing ELASTIC = (args, x) -> elasticIn((x + 0.025D) * 0.975D, args.v1);
    public static final IEasing BOUNCE = (args, x) -> 1D - bounceIn(1D - x, 4.5D + args.v1, 5D + args.v2);
    public static final IEasing SINE = (args, x) -> 1D - Math.sin(((1D - x) * Math.PI) / 2);
    public static final IEasing CIRCLE = (args, x) -> 1D - Math.sqrt(1D - Math.pow(x, 2));

    public static double elasticIn(double x, double amp)
    {
        final double c4 = (2 * Math.PI) / 3;

        amp += 10;

        return -Math.pow(2, amp * x - amp) * Math.sin((x * 10 - 10.75) * c4);
    }

    public static double bounceIn(double x, double n, double lambda)
    {
        return 1 - Math.abs(Math.cos(n * Math.PI * x) * Math.exp(-lambda * x));
    }

    public static IEasing out(IEasing easing)
    {
        return (args, x) -> 1D - easing.calculate(args, 1D - x);
    }

    public static IEasing inOut(IEasing easing)
    {
        return (args, x) ->
        {
            if (x < 0.5D)
            {
                return easing.calculate(args, x * 2) / 2D;
            }

            double newX = (x - 0.5D) * 2;
            double newY = 1D - easing.calculate(args, 1D - newX);

            return newY / 2D + 0.5D;
        };
    }
}