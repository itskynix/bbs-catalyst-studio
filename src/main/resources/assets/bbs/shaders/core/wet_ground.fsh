#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 ScreenToWorld;
uniform mat4 WorldToScreen;
uniform vec4 Eye;
uniform vec4 Map;
uniform vec4 Wet;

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

float noise(vec2 p)
{
    vec2 i = floor(p);
    vec2 f = fract(p);

    f = f * f * (3.0 - 2.0 * f);

    return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), f.x), mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), f.x), f.y);
}

bool open(ivec2 cell, float y)
{
    vec2 top = texelFetch(Sampler2, clamp(cell, ivec2(0), textureSize(Sampler2, 0) - 1), 0).rg;

    return top.g > 0.5 && y >= top.r - 1.05 && y <= top.r + 0.04;
}

vec2 rings(vec2 p, float time, float amount)
{
    vec2 slope = vec2(0.0);

    for (int layer = 0; layer < 2; layer++)
    {
        vec2 grid = p * 2.2 + float(layer) * 7.31;
        vec2 cell = floor(grid);
        float cycle = time * 1.7 + hash(cell + 3.7);
        float slot = floor(cycle);
        float age = cycle - slot;

        if (hash(cell + slot * 1.31) < 0.35 * amount)
        {
            vec2 middle = vec2(0.3) + 0.4 * vec2(hash(cell + slot * 0.71 + 11.0), hash(cell + slot * 0.53 + 23.0));
            vec2 away = fract(grid) - middle;
            float far = length(away);
            float wave = far - age * 0.3;

            slope += away / max(far, 0.001) * sin(wave * 60.0) * exp(-wave * wave * 700.0) * (1.0 - age);
        }
    }

    return slope;
}

void main()
{
    vec2 at = texCoord0;

    if (texture(Sampler1, at).r >= SKY)
    {
        discard;
    }

    vec3 center = place(at);
    float up = smoothstep(0.75, 0.92, facing(at, center).y);
    float reach = 1.0 - smoothstep(76.0, 92.0, length(center.xz));

    if (up * reach <= 0.0)
    {
        discard;
    }

    vec2 local = center.xz + Map.xy;
    float height = center.y + Eye.y;

    if (!open(ivec2(floor(local)), height))
    {
        discard;
    }

    vec2 blend = local - 0.5;
    ivec2 base = ivec2(floor(blend));
    vec2 part = fract(blend);
    float cover = mix(
        mix(open(base, height) ? 1.0 : 0.0, open(base + ivec2(1, 0), height) ? 1.0 : 0.0, part.x),
        mix(open(base + ivec2(0, 1), height) ? 1.0 : 0.0, open(base + ivec2(1, 1), height) ? 1.0 : 0.0, part.x),
        part.y
    );

    float damp = Wet.x * up * reach * mix(0.6, 1.0, cover);
    vec2 world = center.xz + Eye.xz;
    float pattern = noise(world * 0.23) * 0.55 + noise(world * 0.61 + 17.0) * 0.3 + noise(world * 1.9 + 5.0) * 0.15;
    float filled = clamp((Wet.x - 0.25) / 0.75, 0.0, 1.0) * Wet.y;
    float level = mix(0.95, 0.5, min(filled, 1.0)) - max(filled - 1.0, 0.0) * 0.25;
    float puddle = smoothstep(level, level + 0.05, pattern) * smoothstep(0.25, 0.9, cover) * up * reach;

    float distance = length(center);
    vec3 look = center / distance;
    vec2 grain = vec2(hash(floor(world * 16.0)), hash(floor(world * 16.0) + 41.0)) - 0.5;
    float jitter = hash(gl_FragCoord.xy);
    vec3 color = texture(Sampler0, at).rgb;
    vec3 ambient = around(at);
    vec3 from = center + vec3(0.0, 0.015, 0.0);
    float fresnel = 0.04 + 0.96 * pow(1.0 - clamp(-look.y, 0.0, 1.0), 4.0);
    vec3 soft = vec3(0.0);
    vec3 mirror = vec3(0.0);

    if (puddle > 0.01)
    {
        vec2 slope = rings(world, Eye.w, min(Wet.w, 2.0)) * 0.10 / (1.0 + distance * 0.10);
        vec3 ray = reflect(look, normalize(vec3(slope.x, 1.0, slope.y)));

        ray.y = max(ray.y, 0.004);
        mirror = mirrored(from, normalize(ray), jitter, 56, ambient);
    }

    if (puddle < 0.99)
    {
        vec2 along = normalize(look.xz + 0.00001);

        for (int i = 0; i < 3; i++)
        {
            vec2 slope = along * (float(i) - 1.0 + jitter - 0.5) * 0.075 + grain * 0.05;
            vec3 ray = reflect(look, normalize(vec3(slope.x, 1.0, slope.y)));

            ray.y = max(ray.y, 0.004);
            soft += mirrored(from, normalize(ray), jitter, 28, ambient) / 3.0;
        }
    }

    color *= 1.0 - damp * (0.30 + 0.18 * puddle);
    soft = color + soft * (0.07 + fresnel * 0.75) * Wet.z * damp;
    mirror = mix(color, mirror, clamp(fresnel * 1.1 * Wet.z, 0.0, 0.8)) + mirror * 0.14 * Wet.z;

    fragColor = vec4(mix(soft, mirror, puddle), 1.0);
}
