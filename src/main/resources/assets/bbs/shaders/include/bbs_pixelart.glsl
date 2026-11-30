#version 150

vec2 bbs_pixelart_position(vec2 uv, vec2 size)
{
    vec2 texel = uv * size;
    vec2 seam = floor(texel + 0.5);
    vec2 pixel = max(fwidth(texel), vec2(1.0e-5));

    return seam + clamp((texel - seam) / pixel, vec2(-0.5), vec2(0.5));
}

vec4 bbs_pixelart(sampler2D tex, vec2 uv)
{
    vec2 size = vec2(textureSize(tex, 0));
    vec2 texel = bbs_pixelart_position(uv, size) - 0.5;
    vec2 base = floor(texel);
    vec2 weight = texel - base;

    ivec2 last = ivec2(size) - 1;
    ivec2 i0 = clamp(ivec2(base), ivec2(0), last);
    ivec2 i1 = clamp(ivec2(base) + 1, ivec2(0), last);

    vec4 t00 = texelFetch(tex, ivec2(i0.x, i0.y), 0);
    vec4 t10 = texelFetch(tex, ivec2(i1.x, i0.y), 0);
    vec4 t01 = texelFetch(tex, ivec2(i0.x, i1.y), 0);
    vec4 t11 = texelFetch(tex, ivec2(i1.x, i1.y), 0);

    t00.rgb *= t00.a;
    t10.rgb *= t10.a;
    t01.rgb *= t01.a;
    t11.rgb *= t11.a;

    vec4 color = mix(mix(t00, t10, weight.x), mix(t01, t11, weight.x), weight.y);

    return color.a > 0.0 ? vec4(color.rgb / color.a, color.a) : vec4(0.0);
}

float bbs_pixelart_intensity(sampler2D tex, vec2 uv)
{
    vec2 size = vec2(textureSize(tex, 0));
    vec2 texel = bbs_pixelart_position(uv, size) - 0.5;
    vec2 base = floor(texel);
    vec2 weight = texel - base;

    ivec2 last = ivec2(size) - 1;
    ivec2 i0 = clamp(ivec2(base), ivec2(0), last);
    ivec2 i1 = clamp(ivec2(base) + 1, ivec2(0), last);

    float t00 = texelFetch(tex, ivec2(i0.x, i0.y), 0).r;
    float t10 = texelFetch(tex, ivec2(i1.x, i0.y), 0).r;
    float t01 = texelFetch(tex, ivec2(i0.x, i1.y), 0).r;
    float t11 = texelFetch(tex, ivec2(i1.x, i1.y), 0).r;

    return mix(mix(t00, t10, weight.x), mix(t01, t11, weight.x), weight.y);
}
