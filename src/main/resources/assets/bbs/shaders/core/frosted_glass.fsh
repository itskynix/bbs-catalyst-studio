#version 150

/* The picture behind the window, at a quarter and at an eighth of the screen */
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 Rect;
uniform vec2 Pointer;
uniform vec2 FrameSize;
uniform float Corner;
uniform float Focus;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

/* Nine taps in a tent, spread by the given number of the level's own texels */
vec3 tent(sampler2D source, vec2 uv, float spread)
{
    vec2 o = spread / vec2(textureSize(source, 0));

    vec3 sum = texture(source, uv).rgb * 4.0;

    sum += (texture(source, uv + vec2(o.x, 0.0)).rgb + texture(source, uv - vec2(o.x, 0.0)).rgb) * 2.0;
    sum += (texture(source, uv + vec2(0.0, o.y)).rgb + texture(source, uv - vec2(0.0, o.y)).rgb) * 2.0;
    sum += texture(source, uv + o).rgb + texture(source, uv - o).rgb;
    sum += texture(source, uv + vec2(o.x, -o.y)).rgb + texture(source, uv + vec2(-o.x, o.y)).rgb;

    return sum / 16.0;
}

void main()
{
    /* The window's rounded outline, one pixel soft */
    vec2 extent = (Rect.zw - Rect.xy) * 0.5;
    vec2 q = abs(texCoord0 - (Rect.xy + extent)) - extent + Corner;
    float outside = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - Corner;
    float coverage = clamp(0.5 - outside / max(fwidth(texCoord0.x), 0.0001), 0.0, 1.0);

    if (coverage <= 0.0)
    {
        discard;
    }

    /* Full frost at the pointer, feathering away to the light blur */
    float frost = 1.0 - smoothstep(Focus * 0.15, Focus, distance(texCoord0, Pointer));
    vec2 uv = gl_FragCoord.xy / FrameSize;
    vec3 light = mix(tent(Sampler0, uv, 1.5), tent(Sampler1, uv, 1.5), 0.45);
    vec3 color = mix(light, tent(Sampler1, uv, 2.75), frost);

    /* The milk and the fine grain that read as frost even over a flat ground */
    float grain = fract(sin(dot(floor(gl_FragCoord.xy), vec2(12.9898, 78.233))) * 43758.5453) - 0.5;

    color = mix(color, vec3(0.74, 0.82, 0.93), 0.03 + 0.2 * frost);
    color += grain * (0.012 + 0.065 * frost);

    fragColor = vec4(color, coverage * vertexColor.a);
}
