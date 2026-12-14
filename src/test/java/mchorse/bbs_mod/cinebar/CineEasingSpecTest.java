package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;

public class CineEasingSpecTest
{
    public static void main(String[] args)
    {
        CineEasingSpec positional = CineEasingSpec.parse("step(4, 0.5, 0)");
        check(positional.interp() == Interpolations.STEP, "step easing resolves");
        check(positional.v1() == 4D && positional.v2() == 0.5D && positional.v3() == 0D, "positional values parse");

        CineEasingSpec named = CineEasingSpec.parse("STEP(v1=4, v2=0.5, shift=-20%)");
        check(named.v1() == 4D && named.v2() == 0.5D, "named values parse");
        check(named.motionShift() == -0.2F, "named shift parses");
        check(CineEasingSpec.parse("cubic_out(speed=30%)").motionShift() == 0.3F, "speed aliases shift");
        check(CineEasingSpec.parse("linear shift=25%").motionShift() == 0.25F, "unparenthesized named options parse");
        CineEasingSpec bezier = CineEasingSpec.parse("bezier_cubic(0.25, 0.1, 0.25, 1.0)");
        check(bezier.interp() == Interpolations.CUBIC_BEZIER, "bezier alias resolves");
        check(bezier.v1() == 0.25D && bezier.v2() == 0.1D && bezier.v3() == 0.25D && bezier.v4() == 1D, "four positional values parse");
        check(CineEasingSpec.resolveInterp("ease_in_out") == Interpolations.SINE_INOUT, "easing alias resolves");
        for (String name : Interpolations.MAP.keySet())
        {
            check(CineEasingSpec.resolveInterp(name.toUpperCase(java.util.Locale.ROOT)) == Interpolations.MAP.get(name), "map easing resolves: " + name);
        }
        check(CineEasingSpec.parseShift("25%") == 0.25F, "percentage shift parses");
        check(CineEasingSpec.parseShift("-30%") == -0.3F, "negative percentage shift parses");
        check(CineEasingSpec.parseShift("0.2") == 0.2F, "fraction shift parses");
        check(CineEasingSpec.parseShift("80%") == 0.49F, "shift clamps to upper limit");
        check(CineEasingSpec.parseShift("-80%") == -0.49F, "shift clamps to lower limit");

        Keyframe<String> keyframe = new Keyframe<>("test", null, 0F, "value");
        bezier.applyTo(keyframe);
        check(keyframe.getInterpolation().getV1() == 0.25D
            && keyframe.getInterpolation().getV2() == 0.1D
            && keyframe.getInterpolation().getV3() == 0.25D
            && keyframe.getInterpolation().getV4() == 1D, "all interpolation parameters apply");

        CineEasingSpec.parse("back_out(1.7) shift=25%").applyTo(keyframe);
        check(keyframe.getInterpolation().getInterp() == Interpolations.BACK_OUT, "interpolation applies");
        check(keyframe.getInterpolation().getV1() == 1.7D, "parameter applies");
        check(keyframe.getMotionShift() == 0.25F, "motion shift applies");
        check(CineEasingSpec.of(Interpolations.LINEAR).withArgs(1D, 2D, 3D, 4D).withMotionShift(-0.2F).hasArgs(), "wither values are retained");

        CineEasingSpec.parse("constant shift=20%").applyTo(keyframe);
        check(keyframe.getInterpolation().getInterp() == Interpolations.CONST, "constant interpolation applies");
        check(keyframe.getMotionShift() == 0.25F, "unsupported constant shift is ignored");

        check(CineEasingSpec.parseOrDefault("bad-easing", CineEasingSpec.DEFAULT) == CineEasingSpec.DEFAULT, "invalid parse falls back");

        CineEasingSpec header = CineEasingSpec.parse("cubic_inout shift=25%");
        check(header.interp() == Interpolations.CUBIC_INOUT && header.motionShift() == 0.25F, "@tick header spec parses");
        CineEasingSpec backHeader = CineEasingSpec.parse("back_out(1.7) shift=-15%");
        check(backHeader.v1() == 1.7D && backHeader.motionShift() == -0.15F, "@tick header with args parses");
        CineEasingSpec quoted = CineEasingSpec.parse("\"back_out\", v1=1.7, shift=\"-20%\"");
        check(quoted.interp() == Interpolations.BACK_OUT && quoted.v1() == 1.7D && quoted.motionShift() == -0.2F, "easing(\"name\", v1=, shift=\"..\") parses");
        CineEasingSpec movement = CineEasingSpec.parse("cubic_inout(shift=20%)");
        check(movement.interp() == Interpolations.CUBIC_INOUT && movement.motionShift() == 0.2F, "movement string spec parses");
        check(CineEasingSpec.parse("back_out 1.7").v1() == 1.7D, "space separated positional parses");
        check(CineEasingSpec.parse("smooth").interp() == Interpolations.SINE_INOUT, "smooth alias resolves");
        check(CineEasingSpec.parseShift("25") == 0.25F, "bare number above 1 is a percentage");
        check(CineEasingSpec.isValid("") && CineEasingSpec.isValid("cubic_out(shift=25%)") && !CineEasingSpec.isValid("bad-easing"), "isValid matches parse");

        System.out.println("CineEasingSpec checks passed");
    }

    private static void check(boolean condition, String message)
    {
        if (!condition)
        {
            throw new AssertionError(message);
        }
    }
}
