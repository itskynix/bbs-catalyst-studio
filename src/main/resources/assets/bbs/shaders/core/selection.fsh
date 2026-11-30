#version 150

uniform sampler2D Sampler0;

uniform float Phase;

uniform float Scale;

in vec2 texCoord0;

out vec4 fragColor;

float maskAt(vec2 uv)
{
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0)
    {
        return 0.0;
    }

    return texture(Sampler0, uv).r;
}

void main()
{
    ivec2 size = textureSize(Sampler0, 0);
    vec2 texel = 1.0 / vec2(size);

    if (maskAt(texCoord0) < 0.5)
    {
        discard;
    }

    bool edgeLeft  = maskAt(texCoord0 + vec2(-texel.x, 0.0)) < 0.5;
    bool edgeRight = maskAt(texCoord0 + vec2( texel.x, 0.0)) < 0.5;
    bool edgeUp    = maskAt(texCoord0 + vec2(0.0, -texel.y)) < 0.5;
    bool edgeDown  = maskAt(texCoord0 + vec2(0.0,  texel.y)) < 0.5;

    if (!(edgeLeft || edgeRight || edgeUp || edgeDown))
    {
        discard;
    }

    float thickness = 1.0 / max(Scale, 0.0001);
    vec2 inTexel = fract(texCoord0 * vec2(size));
    float dist = 1.0;

    if (edgeLeft)  dist = min(dist, inTexel.x);
    if (edgeRight) dist = min(dist, 1.0 - inTexel.x);
    if (edgeUp)    dist = min(dist, inTexel.y);
    if (edgeDown)  dist = min(dist, 1.0 - inTexel.y);

    if (dist > thickness)
    {
        discard;
    }

    vec2 screen = texCoord0 * vec2(size) * Scale;
    float cell = 4.0;
    float cx = floor(screen.x / cell);
    float cy = floor(screen.y / cell);
    bool white = mod(cx + cy + floor(Phase), 2.0) < 1.0;

    fragColor = white ? vec4(1.0, 1.0, 1.0, 1.0) : vec4(0.0, 0.0, 0.0, 1.0);
}
