package mchorse.bbs_mod.shadergraph;

import mchorse.bbs_mod.triggers.FlowGraph;
import mchorse.bbs_mod.triggers.FlowLink;
import mchorse.bbs_mod.triggers.FlowNode;
import mchorse.bbs_mod.triggers.FlowNodeType;
import mchorse.bbs_mod.triggers.FlowValues;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class ShaderGraphCompiler
{
    private static final String LIBRARY = """
        const float TAU = 6.2831853;

        float nonZero(float v) { return abs(v) < 0.00001 ? 0.00001 : v; }
        vec2 nonZero(vec2 v) { return vec2(nonZero(v.x), nonZero(v.y)); }
        vec3 nonZero(vec3 v) { return vec3(nonZero(v.x), nonZero(v.y), nonZero(v.z)); }

        float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
        vec2 aspect(vec2 v) { return vec2(v.x * Size.x / max(Size.y, 1.0), v.y); }
        vec2 unaspect(vec2 v) { return vec2(v.x * Size.y / max(Size.x, 1.0), v.y); }
        vec3 scene(vec2 at) { return texture(Sampler0, clamp(at, vec2(0.0), vec2(1.0))).rgb; }
        float soft(float low, float high, float v) { float t = clamp((v - low) / nonZero(high - low), 0.0, 1.0); return t * t * (3.0 - 2.0 * t); }

        float hash(vec2 p)
        {
            vec3 q = fract(vec3(p.xyx) * 0.1031);

            q += dot(q, q.yzx + 33.33);

            return fract((q.x + q.y) * q.z);
        }

        float noise(vec2 p)
        {
            vec2 i = floor(p);
            vec2 f = fract(p);

            f = f * f * (3.0 - 2.0 * f);

            return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
        }

        float clouds(vec2 p)
        {
            float sum = 0.0;
            float amount = 0.5;

            for (int i = 0; i < 5; i++)
            {
                sum += noise(p) * amount;
                p = p * 2.03 + 17.1;
                amount *= 0.5;
            }

            return sum / 0.96875;
        }

        float cells(vec2 p, float time)
        {
            vec2 base = floor(p);
            float nearest = 8.0;

            for (int x = -1; x <= 1; x++)
            {
                for (int y = -1; y <= 1; y++)
                {
                    vec2 cell = base + vec2(float(x), float(y));
                    vec2 point = vec2(hash(cell), hash(cell + 71.7));

                    point = 0.5 + 0.5 * sin(time + TAU * point);
                    nearest = min(nearest, length(cell + point - p));
                }
            }

            return clamp(nearest, 0.0, 1.0);
        }

        vec3 adjustHsv(vec3 c, float hue, float saturation, float value)
        {
            float angle = radians(hue);
            vec3 axis = vec3(0.57735);
            vec3 turned = c * cos(angle) + cross(axis, c) * sin(angle) + axis * dot(axis, c) * (1.0 - cos(angle));

            return max(mix(vec3(luma(turned)), turned, saturation) * value, vec3(0.0));
        }

        vec3 overlay(vec3 a, vec3 b)
        {
            return mix(2.0 * a * b, vec3(1.0) - 2.0 * (vec3(1.0) - a) * (vec3(1.0) - b), step(vec3(0.5), a));
        }

        vec2 rotateUv(vec2 at, vec2 center, float angle)
        {
            vec2 d = aspect(at - center);

            return unaspect(vec2(d.x * cos(angle) - d.y * sin(angle), d.x * sin(angle) + d.y * cos(angle))) + center;
        }

        vec2 twirl(vec2 at, vec2 center, float angle, float radius)
        {
            float reach = clamp(1.0 - length(aspect(at - center)) / max(radius, 0.0001), 0.0, 1.0);

            return rotateUv(at, center, angle * reach * reach);
        }

        vec2 waveUv(vec2 at, float amount, float frequency, float speed)
        {
            return at + amount * vec2(sin(at.y * frequency + Time * speed), cos(at.x * frequency + Time * speed));
        }

        vec2 pixelate(vec2 at, float count)
        {
            vec2 grid = max(vec2(count, count * Size.y / max(Size.x, 1.0)), vec2(1.0));

            return (floor(at * grid) + 0.5) / grid;
        }

        vec2 kaleidoscope(vec2 at, float count)
        {
            vec2 d = aspect(at - 0.5);
            float slice = TAU / max(floor(count), 1.0);
            float angle = abs(mod(atan(d.y, d.x), slice) - slice * 0.5);

            return unaspect(vec2(cos(angle), sin(angle)) * length(d)) + 0.5;
        }

        float circle(vec2 at, vec2 center, float radius, float softness)
        {
            return 1.0 - soft(radius, radius + max(softness, 0.0005), length(aspect(at - center)));
        }

        float stripes(vec2 at, float count, float angle)
        {
            vec2 d = aspect(at - 0.5);

            return step(0.5, fract((d.x * cos(angle) + d.y * sin(angle)) * count));
        }

        float checker(vec2 at, float count)
        {
            vec2 cell = floor(aspect(at) * count);

            return mod(cell.x + cell.y, 2.0);
        }

        float glow(vec2 at, vec2 center, float radius)
        {
            float d = length(aspect(at - center)) / max(radius, 0.0001);

            return exp(-d * d) + 0.35 / (1.0 + d * d * 4.0);
        }

        float rays(vec2 at, vec2 center, float count, float speed)
        {
            vec2 d = aspect(at - center);
            float angle = atan(d.y, d.x) / TAU + 0.5;
            float n = max(floor(count), 1.0);
            float a = abs(sin((angle * n + Time * speed * 0.3) * TAU * 0.5));
            float b = abs(sin((angle * (n * 2.0 + 1.0) - Time * speed * 0.2) * TAU * 0.5));

            return pow(a, 6.0) * 0.65 + pow(b, 10.0) * 0.35;
        }

        float edges(vec2 at, float thickness, float threshold)
        {
            vec2 o = max(thickness, 0.0) / max(Size, vec2(1.0));
            float x = luma(scene(at + vec2(o.x, 0.0))) - luma(scene(at - vec2(o.x, 0.0)));
            float y = luma(scene(at + vec2(0.0, o.y))) - luma(scene(at - vec2(0.0, o.y)));

            return soft(threshold * 0.5, threshold + 0.0001, length(vec2(x, y)));
        }

        vec3 blur(vec2 at, float radius)
        {
            vec3 sum = scene(at);
            float weight = 1.0;
            vec2 texel = 1.0 / max(Size, vec2(1.0));

            for (int i = 1; i <= 32; i++)
            {
                float angle = float(i) * 2.3999632;
                float reach = sqrt(float(i) / 32.0);
                float w = exp(-reach * reach * 1.5);

                sum += scene(at + vec2(cos(angle), sin(angle)) * reach * radius * texel) * w;
                weight += w;
            }

            return sum / weight;
        }

        vec3 radialBlur(vec2 at, vec2 center, float amount)
        {
            vec3 sum = vec3(0.0);

            for (int i = 0; i < 24; i++)
            {
                sum += scene(at + (center - at) * amount * (float(i) / 23.0));
            }

            return sum / 24.0;
        }

        """;

    private static final String DEPTH_LIBRARY = """
        float depthAt(vec2 at)
        {
            float near = max(DepthInfo.x, 0.001);
            float far = max(DepthInfo.y, near + 1.0);
            float d = DepthInfo.z < 0.5 ? 1.0 : texture(Sampler1, clamp(at, vec2(0.0), vec2(1.0))).r;

            if (d >= 0.99999)
            {
                return far;
            }

            return 2.0 * near * far / (far + near - (d * 2.0 - 1.0) * (far - near));
        }

        """;

    private static final String SUN_LIBRARY = """
        float sunVisible()
        {
            if (DepthInfo.z < 0.5 || Sun.z <= 0.0)
            {
                return Sun.z;
            }

            float open = 0.0;

            for (int i = 0; i < 16; i++)
            {
                float angle = float(i) * 2.3999632;
                vec2 at = Sun.xy + unaspect(vec2(cos(angle), sin(angle))) * sqrt(float(i) / 16.0) * 0.02;

                open += step(0.99999, texture(Sampler1, clamp(at, vec2(0.0), vec2(1.0))).r);
            }

            return Sun.z * open / 16.0;
        }

        """;

    private record Value(String type, String code) {}

    private static class LoopException extends RuntimeException
    {}

    private final FlowGraph graph;
    private final StringBuilder body = new StringBuilder();
    private final Map<String, Value> values = new HashMap<>();
    private final Set<String> evaluating = new HashSet<>();
    private final Map<Integer, ShaderGraphCode.Parameter> parameters = new LinkedHashMap<>();
    private final List<Float> constants = new ArrayList<>();
    private boolean depth;
    private boolean sun;

    public static ShaderGraphCode compile(FlowGraph graph)
    {
        return new ShaderGraphCompiler(graph).compile();
    }

    public static float[] color(String text)
    {
        int rgb = rgb(text);

        return new float[] {((rgb >> 16) & 0xff) / 255F, ((rgb >> 8) & 0xff) / 255F, (rgb & 0xff) / 255F};
    }

    public static int rgb(String text)
    {
        try
        {
            return Integer.parseInt(text.startsWith("#") ? text.substring(1) : text, 16) & 0xffffff;
        }
        catch (NumberFormatException e)
        {
            return 0xffffff;
        }
    }

    public static float number(String text)
    {
        float value = (float) FlowValues.parse(text, 0D);

        return Float.isFinite(value) ? value : 0F;
    }

    public static float[] pair(String text)
    {
        String[] parts = text == null ? new String[0] : text.trim().split("\\s+");

        return new float[] {parts.length > 0 ? number(parts[0]) : 0F, parts.length > 1 ? number(parts[1]) : 0F};
    }

    private ShaderGraphCompiler(FlowGraph graph)
    {
        this.graph = graph;
    }

    private ShaderGraphCode compile()
    {
        FlowNode output = null;

        for (FlowNode node : this.graph.nodes)
        {
            if (node.type.equals(ShaderNodes.OUTPUT))
            {
                output = node;

                break;
            }
        }

        if (output == null)
        {
            return this.broken("no_output");
        }

        try
        {
            Value color = this.input(output, "color", ShaderNodes.COLOR);
            Value alpha = this.input(output, "alpha", ShaderNodes.FLOAT);

            return new ShaderGraphCode(this.source(color.code(), alpha.code()), new ArrayList<>(this.parameters.values()), this.packed(), this.depth || this.sun, this.sun, null);
        }
        catch (LoopException | StackOverflowError e)
        {
            return this.broken("loop");
        }
    }

    private ShaderGraphCode broken(String problem)
    {
        return new ShaderGraphCode(null, new ArrayList<>(), new float[0], false, false, problem);
    }

    private float[] packed()
    {
        float[] packed = new float[this.constants.size()];

        for (int i = 0; i < packed.length; i++)
        {
            packed[i] = this.constants.get(i);
        }

        return packed;
    }

    private String source(String color, String alpha)
    {
        StringBuilder out = new StringBuilder("#version 150\n\nuniform sampler2D Sampler0;\n");

        if (this.depth || this.sun)
        {
            out.append("uniform sampler2D Sampler1;\nuniform vec3 DepthInfo;\n");
        }

        if (this.sun)
        {
            out.append("uniform vec3 Sun;\n");
        }

        out.append("uniform vec2 Size;\nuniform float Time;\nuniform float Intensity;\n");

        for (ShaderGraphCode.Parameter parameter : this.parameters.values())
        {
            out.append("uniform ").append(parameter.color() ? "vec3 " : "float ").append(parameter.uniform()).append(";\n");
        }

        for (int i = 0; i < (this.constants.size() + 3) / 4; i++)
        {
            out.append("uniform vec4 K").append(i).append(";\n");
        }

        out.append("\nin vec2 texCoord0;\n\nout vec4 fragColor;\n\n").append(LIBRARY);

        if (this.depth)
        {
            out.append(DEPTH_LIBRARY);
        }

        if (this.sun)
        {
            out.append(SUN_LIBRARY);
        }

        out.append("void main()\n{\n    vec2 uv = texCoord0;\n    vec3 original = scene(uv);\n").append(this.body);
        out.append("    vec3 result = ").append(color).append(";\n");
        out.append("    float amount = clamp(").append(alpha).append(" * Intensity, 0.0, 1.0);\n\n");
        out.append("    if (any(isnan(result)) || any(isinf(result)) || isnan(amount))\n    {\n        result = original;\n        amount = 0.0;\n    }\n\n");
        out.append("    fragColor = vec4(mix(original, clamp(result, 0.0, 1.0), amount), 1.0);\n}\n");

        return out.toString();
    }

    private String constant(float value)
    {
        int index = this.constants.size();

        this.constants.add(value);

        return "K" + index / 4 + "." + "xyzw".charAt(index % 4);
    }

    private Value literal(String type, String text)
    {
        if (type.equals(ShaderNodes.VEC2))
        {
            if (text.equals(ShaderNodes.SCREEN_UV))
            {
                return new Value(type, "uv");
            }

            float[] pair = pair(text);

            return new Value(type, "vec2(" + this.constant(pair[0]) + ", " + this.constant(pair[1]) + ")");
        }

        if (type.equals(ShaderNodes.COLOR))
        {
            if (text.equals(ShaderNodes.SCENE))
            {
                return new Value(type, "original");
            }

            float[] color = color(text);

            return new Value(type, "vec3(" + this.constant(color[0]) + ", " + this.constant(color[1]) + ", " + this.constant(color[2]) + ")");
        }

        return new Value(ShaderNodes.FLOAT, this.constant(number(text)));
    }

    private Value input(FlowNode node, String pin, String type)
    {
        Value wired = this.wired(node, pin);

        if (wired != null)
        {
            return convert(wired, type);
        }

        if (type.equals(node.declaredInputType(pin)))
        {
            return this.literal(type, node.param(pin));
        }

        return convert(this.literal(ShaderNodes.FLOAT, node.param(pin)), type);
    }

    private Value wired(FlowNode node, String pin)
    {
        FlowLink link = this.graph.dataInto(node.id, pin);
        FlowNode from = link == null ? null : this.graph.get(link.from());

        return from == null ? null : this.output(from, link.pin());
    }

    private static Value convert(Value value, String type)
    {
        if (value.type().equals(type))
        {
            return value;
        }

        String code = value.code();

        return new Value(type, switch (type)
        {
            case ShaderNodes.VEC2 -> value.type().equals(ShaderNodes.COLOR) ? code + ".xy" : "vec2(" + code + ")";
            case ShaderNodes.COLOR -> value.type().equals(ShaderNodes.VEC2) ? "vec3(" + code + ", 0.0)" : "vec3(" + code + ")";
            default -> value.type().equals(ShaderNodes.COLOR) ? "luma(" + code + ")" : code + ".x";
        });
    }

    private static int rank(String type)
    {
        return type.equals(ShaderNodes.COLOR) ? 2 : type.equals(ShaderNodes.VEC2) ? 1 : 0;
    }

    private static String glsl(String type)
    {
        return type.equals(ShaderNodes.COLOR) ? "vec3" : type.equals(ShaderNodes.VEC2) ? "vec2" : "float";
    }

    private Value output(FlowNode node, String pin)
    {
        String key = node.id + "." + pin;
        Value known = this.values.get(key);

        if (known != null)
        {
            return known;
        }

        FlowNodeType type = node.getType();
        String code = ShaderNodes.code(node.type, pin);

        if (type == null || code == null)
        {
            return new Value(ShaderNodes.FLOAT, "0.0");
        }

        if (node.type.equals(ShaderNodes.PARAM) || node.type.equals(ShaderNodes.COLOR_PARAM))
        {
            return this.parameter(node);
        }

        if (!this.evaluating.add(key))
        {
            throw new LoopException();
        }

        String wide = ShaderNodes.FLOAT;

        for (FlowNodeType.DataPin input : type.dataInputs)
        {
            Value wired = input.type().equals(ShaderNodes.ANY) ? this.wired(node, input.id()) : null;

            if (wired != null && rank(wired.type()) > rank(wide))
            {
                wide = wired.type();
            }
        }

        for (FlowNodeType.DataPin input : type.dataInputs)
        {
            String slot = "{" + input.id() + "}";

            if (code.contains(slot))
            {
                code = code.replace(slot, this.input(node, input.id(), input.type().equals(ShaderNodes.ANY) ? wide : input.type()).code());
            }
        }

        String result = this.outputType(type, pin, wide);

        this.evaluating.remove(key);
        this.depth |= node.type.equals("sg_depth");
        this.sun |= node.type.equals("sg_sun");

        String name = "n" + node.id + "_" + pin;

        this.body.append("    ").append(glsl(result)).append(' ').append(name).append(" = ").append(code.replace("T(", glsl(wide) + "(")).append(";\n");

        Value value = new Value(result, name);

        this.values.put(key, value);

        return value;
    }

    private String outputType(FlowNodeType type, String pin, String wide)
    {
        for (FlowNodeType.DataPin output : type.dataOutputs)
        {
            if (output.id().equals(pin))
            {
                return output.type().equals(ShaderNodes.ANY) ? wide : output.type();
            }
        }

        return ShaderNodes.FLOAT;
    }

    private Value parameter(FlowNode node)
    {
        boolean color = node.type.equals(ShaderNodes.COLOR_PARAM);
        String text = node.param("default");
        ShaderGraphCode.Parameter parameter = this.parameters.computeIfAbsent(node.id, (id) -> new ShaderGraphCode.Parameter(id, color, color ? color(text) : new float[] {number(text)}));

        return new Value(color ? ShaderNodes.COLOR : ShaderNodes.FLOAT, parameter.uniform());
    }
}
