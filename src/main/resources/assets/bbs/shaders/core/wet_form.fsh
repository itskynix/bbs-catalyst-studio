#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 ScreenToWorld;
uniform mat4 WorldToScreen;
uniform vec4 Eye;
uniform vec4 Map;
uniform mat4 WorldToForm;
uniform vec4 Low;
uniform vec4 High;

in vec2 texCoord0;

out vec4 fragColor;

const float SKY = 0.99999;

float hash(vec2 p)
{
    vec3 q = fract(vec3(p.xyx) * 0.1031);

    q += dot(q, q.yzx + 33.33);

    return fract((q.x + q.y) * q.z);
}

float linear(float depth)
{
    float near = 0.05;
    float z = depth * 2.0 - 1.0;

    return 2.0 * near * Map.z / (Map.z + near - z * (Map.z - near));
}

vec3 place(vec2 at)
{
    vec4 p = ScreenToWorld * vec4(vec3(at, texture(Sampler1, at).r) * 2.0 - 1.0, 1.0);

    return p.xyz / p.w;
}

vec3 facing(vec2 at, vec3 center)
{
    vec2 texel = 1.0 / vec2(textureSize(Sampler1, 0));
    vec3 r = place(at + vec2(texel.x, 0.0)) - center;
    vec3 l = center - place(at - vec2(texel.x, 0.0));
    vec3 u = place(at + vec2(0.0, texel.y)) - center;
    vec3 d = center - place(at - vec2(0.0, texel.y));
    vec3 n = normalize(cross(dot(r, r) < dot(l, l) ? r : l, dot(u, u) < dot(d, d) ? u : d));

    return dot(n, center) > 0.0 ? -n : n;
}

vec3 around(vec2 at)
{
    vec3 sum = vec3(0.0);

    for (int i = 0; i < 8; i++)
    {
        float angle = float(i) * 0.7853982;

        sum += texture(Sampler0, clamp(at + vec2(cos(angle), sin(angle)) * 0.12, 0.002, 0.998)).rgb;
    }

    return sum * 0.125;
}

vec3 mirrored(vec3 from, vec3 ray, float jitter, int steps, vec3 ambient)
{
    vec4 start = WorldToScreen * vec4(from, 1.0);
    vec4 step = WorldToScreen * vec4(ray, 0.0);
    float reach = 70.0;

    if (step.w < 0.0)
    {
        reach = min(reach, (start.w - 0.06) / -step.w);
    }

    if (start.w <= 0.06 || reach <= 0.0)
    {
        return ambient * 0.8;
    }

    vec4 end = start + step * reach;
    vec3 a = vec3(start.xy / start.w * 0.5 + 0.5, 1.0 / start.w);
    vec3 b = vec3(end.xy / end.w * 0.5 + 0.5, 1.0 / end.w);
    vec2 way = b.xy - a.xy;
    float limit = 1.0;

    if (abs(way.x) > 0.00001)
    {
        limit = min(limit, ((way.x > 0.0 ? 1.0 : 0.0) - a.x) / way.x);
    }

    if (abs(way.y) > 0.00001)
    {
        limit = min(limit, ((way.y > 0.0 ? 1.0 : 0.0) - a.y) / way.y);
    }

    float before = 0.0;
    float beforeDeep = start.w;
    vec3 miss = ambient * 0.8;

    for (int i = 0; i < steps; i++)
    {
        float s = (float(i) + 0.35 + jitter * 0.65) / float(steps);

        s = s * mix(s, 1.0, 0.45) * limit;

        vec3 at = mix(a, b, s);
        float deep = 1.0 / at.z;
        float depth = texture(Sampler1, at.xy).r;

        if (depth >= SKY)
        {
            miss = texture(Sampler0, at.xy).rgb;
        }
        else
        {
            float scene = linear(depth);
            float slack = 0.02 + scene * 0.002;

            if (max(deep, beforeDeep) > scene + slack && min(deep, beforeDeep) < scene + 0.7 + scene * 0.01)
            {
                float low = before;
                float high = s;

                for (int j = 0; j < 5; j++)
                {
                    float middle = (low + high) * 0.5;
                    vec3 probe = mix(a, b, middle);

                    if (1.0 / probe.z > linear(texture(Sampler1, probe.xy).r) + slack)
                    {
                        high = middle;
                    }
                    else
                    {
                        low = middle;
                    }
                }

                vec3 spot = mix(a, b, high);

                if (abs(1.0 / spot.z - linear(texture(Sampler1, spot.xy).r)) < 0.6 + scene * 0.03)
                {
                    vec2 edge = smoothstep(vec2(0.0), vec2(0.08), spot.xy) * (1.0 - smoothstep(vec2(0.92), vec2(1.0), spot.xy));

                    return mix(ambient * 0.8, texture(Sampler0, spot.xy).rgb, edge.x * edge.y);
                }
            }
        }

        if (depth < SKY && deep <= linear(depth))
        {
            miss = texture(Sampler0, at.xy).rgb;
        }

        before = s;
        beforeDeep = deep;
    }

    return miss;
}

void main()
{
    if (gl_FrontFacing)
    {
        discard;
    }

    vec2 at = gl_FragCoord.xy / vec2(textureSize(Sampler0, 0));

    if (texture(Sampler1, at).r >= SKY)
    {
        discard;
    }

    vec3 center = place(at);
    vec3 local = (WorldToForm * vec4(center, 1.0)).xyz;
    vec3 nearest = clamp(local, Low.xyz, High.xyz);
    float scale = length(WorldToForm[0].xyz);
    float wet = Low.w * (1.0 - smoothstep(0.1, 0.48, length(local - nearest) / scale));

    if (wet <= 0.01)
    {
        discard;
    }

    vec3 normal = facing(at, center);
    ivec2 cell = ivec2(floor(center.xz + Map.xy));
    float top = texelFetch(Sampler2, clamp(cell, ivec2(0), textureSize(Sampler2, 0) - 1), 0).r;
    float height = center.y + Eye.y;

    if (normal.y > 0.75 && height < top + 0.05)
    {
        discard;
    }

    if (High.w > 0.5)
    {
        vec3 inside = min(local - Low.xyz, High.xyz - local) / scale;

        wet *= max(smoothstep(0.6, 0.9, normal.y) * step(0.45, (local.y - Low.y) / (High.y - Low.y)), 1.0 - smoothstep(0.2, 0.45, min(inside.x, inside.z)));
    }

    float distance = length(center);
    vec3 look = center / distance;
    vec3 ray = reflect(look, normal);
    vec3 ambient = around(at);
    vec3 image = mirrored(center + normal * 0.03, ray, hash(gl_FragCoord.xy), 20, ambient);
    vec3 glow = ambient;

    for (int i = 0; i < 8; i++)
    {
        float angle = float(i) * 0.7853982 + 0.4;

        glow = max(glow, texture(Sampler0, clamp(at + vec2(cos(angle), sin(angle)) * 0.07, 0.002, 0.998)).rgb * 0.8);
    }

    float fresnel = 0.05 + 0.95 * pow(1.0 - clamp(dot(-look, normal), 0.0, 1.0), 3.0);
    vec3 side = abs(normal);
    vec2 skin = (side.y > 0.7 ? local.xz : side.x > side.z ? local.zy : local.xy) / scale;
    float near = 1.0 - smoothstep(5.0, 16.0, distance);
    float drop = 0.0;

    if (side.y > 0.7)
    {
        vec2 bead = floor(skin * 40.0);

        drop = step(0.93, hash(bead + floor(Eye.w * 3.0 + hash(bead)) * 17.0));
    }
    else
    {
        float column = floor(skin.x * 44.0);
        float pace = 0.25 + hash(vec2(column, 7.0)) * 0.7;
        float run = skin.y * 1.6 + Eye.w * pace + hash(vec2(column, 3.0)) * 9.0;
        float tail = fract(run);

        drop = step(0.62, hash(vec2(column, floor(run)))) * (1.0 - smoothstep(0.0, 0.32, tail)) * smoothstep(0.0, 0.02, tail);
    }

    drop *= near * smoothstep(0.2, 0.8, Low.w);

    vec3 shine = image * (0.06 + fresnel * 0.9) + glow * 0.05 + (glow * 0.30 + vec3(0.75, 0.86, 1.0) * Map.w * 0.07) * drop;

    fragColor = vec4(shine * wet, 1.0);
}
