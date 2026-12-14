package mchorse.bbs_mod.client;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class WorldBendShader
{
    public static final String ENABLED = "bbsBendOn";
    public static final String INVERSE = "bbsBendInverse";
    public static final String FORWARD = "bbsBendForward";
    public static final String ORIGIN = "bbsBendOrigin";
    public static final String AXIS = "bbsBendAxis";
    public static final String SHAPE = "bbsBendShape";
    public static final String WAVE = "bbsBendWave";
    public static final String RANGE = "bbsBendRange";
    public static final String EYE = "bbsBendEye";
    public static final String EYE_ANGLE = "bbsBendEyeAngle";
    public static final String EXTRA = "bbsBendExtra";

    public static final int STEPS = 16;

    private static final Pattern MAIN = Pattern.compile("\\bvoid\\s+main\\s*\\(\\s*(?:void)?\\s*\\)");
    private static final Pattern VERSION = Pattern.compile("#version\\s+(\\d+)");
    private static final Pattern OUTPUT = Pattern.compile("(?m)^\\s*(?:layout\\s*\\([^)]*\\)\\s*)?out\\s+vec4\\s+(\\w+)\\s*;");

    private static final String VERTEX = String.join("\n",
        "",
        "uniform int bbsBendOn;",
        "uniform mat4 bbsBendInverse;",
        "uniform mat4 bbsBendForward;",
        "uniform vec3 bbsBendOrigin;",
        "uniform vec3 bbsBendAxis;",
        "uniform vec4 bbsBendShape;",
        "uniform vec4 bbsBendWave;",
        "uniform vec2 bbsBendRange;",
        "uniform vec4 bbsBendEye;",
        "uniform vec2 bbsBendEyeAngle;",
        "uniform vec2 bbsBendExtra;",
        "",
        "#if __VERSION__ >= 130",
        "out vec3 bbsBendOld;",
        "out vec3 bbsBendNew;",
        "#define BBS_BEND_VARYING",
        "#endif",
        "",
        "float bbsBendRamp(float s)",
        "{",
        "    float t = clamp((s - bbsBendRange.x) / bbsBendRange.y, 0.0, 1.0);",
        "    return t * t * (3.0 - 2.0 * t);",
        "}",
        "",
        "float bbsBendSlope(float s)",
        "{",
        "    float t = clamp((s - bbsBendRange.x) / bbsBendRange.y, 0.0, 1.0);",
        "    return 6.0 * t * (1.0 - t) / bbsBendRange.y;",
        "}",
        "",
        "vec3 bbsBendCurve(float s, float bend)",
        "{",
        "    if (s <= bbsBendRange.x) return vec3(s, 0.0, 0.0);",
        "    float l = min(s - bbsBendRange.x, bbsBendRange.y);",
        "    float h = l / " + STEPS + ".0;",
        "    vec2 sum = vec2(0.0);",
        "    for (int i = 0; i <= " + STEPS + "; i++)",
        "    {",
        "        float w = (i == 0 || i == " + STEPS + ") ? 1.0 : (mod(float(i), 2.0) > 0.5 ? 4.0 : 2.0);",
        "        float a = bend * bbsBendRamp(bbsBendRange.x + float(i) * h);",
        "        sum += w * vec2(cos(a), sin(a));",
        "    }",
        "    float end = bend * bbsBendRamp(s);",
        "    vec2 point = vec2(bbsBendRange.x, 0.0) + sum * h / 3.0;",
        "    point += max(s - bbsBendRange.x - bbsBendRange.y, 0.0) * vec2(cos(end), sin(end));",
        "    return vec3(point, end);",
        "}",
        "",
        "vec2 bbsBendArc(vec2 p, float viewer, float bend, vec2 eye, float eyeAngle)",
        "{",
        "    if (abs(bend) < 0.0001) return p;",
        "    vec3 here = bbsBendCurve(p.x, bend);",
        "    float k = bend * bbsBendSlope(p.x);",
        "    float y = p.y;",
        "    if (y * k > 0.0)",
        "    {",
        "        float t = 0.45 / abs(k);",
        "        float m = abs(y);",
        "        if (m > t) m = t + t * (1.0 - exp((t - m) / t));",
        "        y = sign(y) * m;",
        "    }",
        "    vec2 d = here.xy + y * vec2(-sin(here.z), cos(here.z)) - eye;",
        "    float c = cos(eyeAngle);",
        "    float n = sin(eyeAngle);",
        "    return vec2(viewer + d.x * c + d.y * n, d.y * c - d.x * n);",
        "}",
        "",
        "vec3 bbsBendPoint(vec3 position)",
        "{",
        "    vec3 right = normalize(cross(bbsBendAxis, vec3(0.0, 1.0, 0.0)));",
        "    vec3 local = position - bbsBendOrigin;",
        "    float viewer = -dot(bbsBendOrigin, bbsBendAxis);",
        "    float s = dot(local, bbsBendAxis);",
        "    float u = dot(local, right);",
        "    float v = local.y;",
        "    float away = abs(s - viewer);",
        "    float fade = bbsBendRamp(away);",
        "    float phase = s * bbsBendWave.y - bbsBendWave.z;",
        "    float scale = max((1.0 + bbsBendWave.w * fade * sin(phase)) * (1.0 - bbsBendExtra.x * fade), 0.05);",
        "    u = u * scale + bbsBendExtra.y * fade * asin(sin(phase)) * 0.63662;",
        "    v = v * scale + bbsBendWave.x * fade * sin(phase);",
        "    s += bbsBendShape.w * sign(s - viewer) * max(away - bbsBendRange.x, 0.0);",
        "    float angle = bbsBendShape.x * (bbsBendRamp(s) - bbsBendRamp(viewer));",
        "    vec2 turned = vec2(u * cos(angle) - v * sin(angle), u * sin(angle) + v * cos(angle));",
        "    vec2 side = bbsBendArc(vec2(s, turned.x), viewer, bbsBendShape.z, bbsBendEye.xy, bbsBendEyeAngle.x);",
        "    vec2 up = bbsBendArc(vec2(side.x, turned.y), viewer, bbsBendShape.y, bbsBendEye.zw, bbsBendEyeAngle.y);",
        "    return bbsBendOrigin + bbsBendAxis * up.x + right * side.y + vec3(0.0, up.y, 0.0);",
        "}",
        "",
        "void main()",
        "{",
        "    bbsBendOriginalMain();",
        "#ifdef BBS_BEND_VARYING",
        "    bbsBendOld = vec3(0.0);",
        "    bbsBendNew = vec3(0.0);",
        "#endif",
        "    if (bbsBendOn == 0 || abs(gl_Position.w - 1.0) < 0.000001) return;",
        "    vec4 world = bbsBendInverse * gl_Position;",
        "    vec3 before = world.xyz / world.w;",
        "    vec3 after = bbsBendPoint(before);",
        "    gl_Position += world.w * (bbsBendForward * vec4(after - before, 0.0));",
        "#ifdef BBS_BEND_VARYING",
        "    bbsBendOld = before;",
        "    bbsBendNew = after;",
        "#endif",
        "}",
        ""
    );

    private static final String FRAGMENT = String.join("\n",
        "",
        "uniform int bbsBendOn;",
        "in vec3 bbsBendOld;",
        "in vec3 bbsBendNew;",
        "",
        "float bbsBendShade(vec3 n)",
        "{",
        "    n = normalize(n);",
        "    return n.x * n.x * 0.6 + n.z * n.z * 0.8 + n.y * n.y * (n.y > 0.0 ? 1.0 : 0.5);",
        "}",
        "",
        "void main()",
        "{",
        "    bbsBendFragmentMain();",
        "    if (bbsBendOn == 0) return;",
        "    vec3 before = cross(dFdx(bbsBendOld), dFdy(bbsBendOld));",
        "    vec3 after = cross(dFdx(bbsBendNew), dFdy(bbsBendNew));",
        "    if (dot(before, before) < 1e-16 || dot(after, after) < 1e-16) return;",
        "    if (dot(after, bbsBendNew) > 0.0)",
        "    {",
        "        before = -before;",
        "        after = -after;",
        "    }",
        "    %s.rgb *= clamp(bbsBendShade(after) / bbsBendShade(before), 0.5, 2.0);",
        "}",
        ""
    );

    public static String patchVertex(String source)
    {
        if (source.contains(ENABLED))
        {
            return source;
        }

        Matcher matcher = MAIN.matcher(source);

        if (!matcher.find())
        {
            return source;
        }

        return matcher.replaceAll("void bbsBendOriginalMain()") + VERTEX;
    }

    public static String patchFragment(String source)
    {
        if (source.contains(ENABLED) || source.contains("iris_"))
        {
            return source;
        }

        Matcher version = VERSION.matcher(source);
        Matcher output = OUTPUT.matcher(source);
        Matcher main = MAIN.matcher(source);

        if (!version.find() || Integer.parseInt(version.group(1)) < 130 || !output.find() || !main.find())
        {
            return source;
        }

        return main.replaceAll("void bbsBendFragmentMain()") + String.format(FRAGMENT, output.group(1));
    }
}
