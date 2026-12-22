package mchorse.bbs_mod.shadergraph;

import mchorse.bbs_mod.triggers.FlowNodeType;
import mchorse.bbs_mod.triggers.FlowNodeType.Kind;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiFunction;

public class ShaderNodes
{
    public static final String OUTPUT = "sg_output";
    public static final String PARAM = "sg_param";
    public static final String COLOR_PARAM = "sg_color_param";

    public static final String FLOAT = "float";
    public static final String VEC2 = "vec2";
    public static final String COLOR = "color";
    public static final String ANY = "any";

    public static final String SCREEN_UV = "uv";
    public static final String SCENE = "scene";

    private static final Map<String, String> CODE = new HashMap<>();

    private static BiFunction<String, Kind, FlowNodeType> registry;

    public static void register(BiFunction<String, Kind, FlowNodeType> factory)
    {
        registry = factory;

        inputs();
        colors();
        positions();
        patterns();
        math();

        add(OUTPUT, Kind.SH_OUTPUT).data("color", COLOR, SCENE).data("alpha", FLOAT, "1");

        registry = null;
    }

    public static String code(String type, String pin)
    {
        return CODE.get(type + "." + pin);
    }

    private static FlowNodeType add(String id, Kind kind)
    {
        return registry.apply(id, kind);
    }

    private static void out(FlowNodeType type, String pin, String kind, String code)
    {
        type.value(pin, kind);
        CODE.put(type.id + "." + pin, code);
    }

    private static void inputs()
    {
        FlowNodeType type = add("sg_scene", Kind.SH_INPUT).data("uv", VEC2, SCREEN_UV);

        out(type, "color", COLOR, "scene({uv})");

        type = add("sg_depth", Kind.SH_INPUT).data("uv", VEC2, SCREEN_UV);
        out(type, "distance", FLOAT, "depthAt({uv})");

        type = add("sg_uv", Kind.SH_INPUT);
        out(type, "uv", VEC2, "uv");
        out(type, "x", FLOAT, "uv.x");
        out(type, "y", FLOAT, "uv.y");

        type = add("sg_time", Kind.SH_INPUT).data("speed", FLOAT, "1");
        out(type, "seconds", FLOAT, "(Time * {speed})");

        type = add("sg_sun", Kind.SH_INPUT);
        out(type, "uv", VEC2, "Sun.xy");
        out(type, "visible", FLOAT, "sunVisible()");

        out(add(PARAM, Kind.SH_INPUT).param("name", "").param("default", "1"), "value", FLOAT, "");
        out(add(COLOR_PARAM, Kind.SH_INPUT).param("name", "").param("default", "#ffffff"), "color", COLOR, "");
    }

    private static void colors()
    {
        FlowNodeType type = add("sg_make_color", Kind.SH_COLOR).data("r", FLOAT, "1").data("g", FLOAT, "1").data("b", FLOAT, "1");

        out(type, "color", COLOR, "vec3({r}, {g}, {b})");

        type = add("sg_split_color", Kind.SH_COLOR).data("color", COLOR, SCENE);
        out(type, "r", FLOAT, "{color}.r");
        out(type, "g", FLOAT, "{color}.g");
        out(type, "b", FLOAT, "{color}.b");

        type = add("sg_luma", Kind.SH_COLOR).data("color", COLOR, SCENE);
        out(type, "value", FLOAT, "luma({color})");

        type = add("sg_ramp", Kind.SH_COLOR).data("value", FLOAT, "0.5").data("from", COLOR, "#000000").data("to", COLOR, "#ffffff");
        out(type, "color", COLOR, "mix({from}, {to}, clamp({value}, 0.0, 1.0))");

        type = add("sg_contrast", Kind.SH_COLOR).data("color", COLOR, SCENE).data("brightness", FLOAT, "0").data("contrast", FLOAT, "1");
        out(type, "color", COLOR, "max(({color} - 0.5) * {contrast} + 0.5 + {brightness}, vec3(0.0))");

        type = add("sg_hsv", Kind.SH_COLOR).data("color", COLOR, SCENE).data("hue", FLOAT, "0").data("saturation", FLOAT, "1").data("value", FLOAT, "1");
        out(type, "color", COLOR, "adjustHsv({color}, {hue}, {saturation}, {value})");

        type = add("sg_invert", Kind.SH_COLOR).data("color", COLOR, SCENE);
        out(type, "color", COLOR, "(vec3(1.0) - {color})");

        type = add("sg_posterize", Kind.SH_COLOR).data("color", COLOR, SCENE).data("levels", FLOAT, "4");
        out(type, "color", COLOR, "(floor({color} * max({levels}, 1.0) + 0.5) / max({levels}, 1.0))");

        type = add("sg_screen", Kind.SH_COLOR).data("a", COLOR, SCENE).data("b", COLOR, "#000000");
        out(type, "color", COLOR, "(vec3(1.0) - (vec3(1.0) - clamp({a}, 0.0, 1.0)) * (vec3(1.0) - clamp({b}, 0.0, 1.0)))");

        type = add("sg_overlay", Kind.SH_COLOR).data("a", COLOR, SCENE).data("b", COLOR, "#808080");
        out(type, "color", COLOR, "overlay({a}, {b})");
    }

    private static void positions()
    {
        FlowNodeType type = add("sg_make_uv", Kind.SH_UV).data("x", FLOAT, "0.5").data("y", FLOAT, "0.5");

        out(type, "uv", VEC2, "vec2({x}, {y})");

        type = add("sg_split_uv", Kind.SH_UV).data("uv", VEC2, SCREEN_UV);
        out(type, "x", FLOAT, "{uv}.x");
        out(type, "y", FLOAT, "{uv}.y");

        type = add("sg_tile", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("scale", VEC2, "1 1").data("offset", VEC2, "0 0");
        out(type, "uv", VEC2, "({uv} * {scale} + {offset})");

        type = add("sg_zoom", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("zoom", FLOAT, "1.2");
        out(type, "uv", VEC2, "(({uv} - {center}) / nonZero({zoom}) + {center})");

        type = add("sg_rotate", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("angle", FLOAT, "15");
        out(type, "uv", VEC2, "rotateUv({uv}, {center}, radians({angle}))");

        type = add("sg_twirl", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("angle", FLOAT, "90").data("radius", FLOAT, "0.5");
        out(type, "uv", VEC2, "twirl({uv}, {center}, radians({angle}), {radius})");

        type = add("sg_wave", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("amount", FLOAT, "0.01").data("frequency", FLOAT, "20").data("speed", FLOAT, "2");
        out(type, "uv", VEC2, "waveUv({uv}, {amount}, {frequency}, {speed})");

        type = add("sg_pixelate", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("count", FLOAT, "160");
        out(type, "uv", VEC2, "pixelate({uv}, {count})");

        type = add("sg_kaleidoscope", Kind.SH_UV).data("uv", VEC2, SCREEN_UV).data("count", FLOAT, "6");
        out(type, "uv", VEC2, "kaleidoscope({uv}, {count})");
    }

    private static void patterns()
    {
        FlowNodeType type = add("sg_noise", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("scale", FLOAT, "8").data("speed", FLOAT, "0");

        out(type, "value", FLOAT, "noise(aspect({uv}) * {scale} + Time * {speed})");

        type = add("sg_clouds", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("scale", FLOAT, "4").data("speed", FLOAT, "0.2");
        out(type, "value", FLOAT, "clouds(aspect({uv}) * {scale} + Time * {speed})");

        type = add("sg_cells", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("scale", FLOAT, "8").data("speed", FLOAT, "0.5");
        out(type, "value", FLOAT, "cells(aspect({uv}) * {scale}, Time * {speed})");

        type = add("sg_circle", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("radius", FLOAT, "0.3").data("softness", FLOAT, "0.05");
        out(type, "value", FLOAT, "circle({uv}, {center}, {radius}, {softness})");

        type = add("sg_stripes", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("count", FLOAT, "10").data("angle", FLOAT, "0");
        out(type, "value", FLOAT, "stripes({uv}, {count}, radians({angle}))");

        type = add("sg_checker", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("count", FLOAT, "10");
        out(type, "value", FLOAT, "checker({uv}, {count})");

        type = add("sg_glow", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("radius", FLOAT, "0.2");
        out(type, "value", FLOAT, "glow({uv}, {center}, {radius})");

        type = add("sg_rays", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("count", FLOAT, "12").data("speed", FLOAT, "0.3");
        out(type, "value", FLOAT, "rays({uv}, {center}, {count}, {speed})");

        type = add("sg_edges", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("thickness", FLOAT, "1").data("threshold", FLOAT, "0.2");
        out(type, "value", FLOAT, "edges({uv}, {thickness}, {threshold})");

        type = add("sg_blur", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("radius", FLOAT, "6");
        out(type, "color", COLOR, "blur({uv}, {radius})");

        type = add("sg_radial_blur", Kind.SH_PATTERN).data("uv", VEC2, SCREEN_UV).data("center", VEC2, "0.5 0.5").data("amount", FLOAT, "0.2");
        out(type, "color", COLOR, "radialBlur({uv}, {center}, {amount})");
    }

    private static void math()
    {
        binary("sg_add", "0", "({a} + {b})");
        binary("sg_subtract", "0", "({a} - {b})");
        binary("sg_multiply", "1", "({a} * {b})");
        binary("sg_divide", "1", "({a} / nonZero({b}))");
        binary("sg_min", "1", "min({a}, {b})");
        binary("sg_max", "0", "max({a}, {b})");
        binary("sg_power", "2", "pow(max({a}, T(0.0)), {b})");

        FlowNodeType type = add("sg_mix", Kind.SH_MATH).data("a", ANY, "0").data("b", ANY, "1").data("amount", FLOAT, "0.5");

        out(type, "result", ANY, "mix({a}, {b}, {amount})");

        type = add("sg_clamp", Kind.SH_MATH).data("value", ANY, "0").data("min", FLOAT, "0").data("max", FLOAT, "1");
        out(type, "result", ANY, "min(max({value}, T({min})), T({max}))");

        type = add("sg_smoothstep", Kind.SH_MATH).data("value", FLOAT, "0.5").data("low", FLOAT, "0").data("high", FLOAT, "1");
        out(type, "result", FLOAT, "soft({low}, {high}, {value})");

        type = add("sg_step", Kind.SH_MATH).data("value", FLOAT, "0.5").data("threshold", FLOAT, "0.5");
        out(type, "result", FLOAT, "step({threshold}, {value})");

        type = add("sg_remap", Kind.SH_MATH).data("value", FLOAT, "0.5").data("in_min", FLOAT, "0").data("in_max", FLOAT, "1").data("out_min", FLOAT, "0").data("out_max", FLOAT, "10");
        out(type, "result", FLOAT, "({out_min} + ({value} - {in_min}) / nonZero({in_max} - {in_min}) * ({out_max} - {out_min}))");

        unary("sg_sine", "sin({value})");
        unary("sg_absolute", "abs({value})");
        unary("sg_fraction", "fract({value})");
        unary("sg_one_minus", "(T(1.0) - {value})");
    }

    private static void binary(String id, String second, String code)
    {
        out(add(id, Kind.SH_MATH).data("a", ANY, "0").data("b", ANY, second), "result", ANY, code);
    }

    private static void unary(String id, String code)
    {
        out(add(id, Kind.SH_MATH).data("value", ANY, "0"), "result", ANY, code);
    }
}
