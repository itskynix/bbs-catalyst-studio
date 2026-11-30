#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;
uniform int PassMode;

uniform vec4 DissolveParams;
uniform vec4 DissolveBurn;
uniform vec2 DissolveRange;
uniform vec4 SlicePlane;
uniform vec4 MaterialMask;

in float vertexDistance;
in vec4 vertexColor;
in vec4 lightMapColor;
in vec4 overlayColor;
in vec2 texCoord0;
in vec4 normal;
in vec3 dissolvePos;
in vec3 slicePos;
in vec3 localPos;

out vec4 fragColor;

float hash31(vec3 p)
{
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);

    return fract((p.x + p.y) * p.z);
}

float vnoise(vec3 x)
{
    vec3 i = floor(x);
    vec3 f = fract(x);

    f = f * f * (3.0 - 2.0 * f);

    return mix(
        mix(mix(hash31(i), hash31(i + vec3(1.0, 0.0, 0.0)), f.x), mix(hash31(i + vec3(0.0, 1.0, 0.0)), hash31(i + vec3(1.0, 1.0, 0.0)), f.x), f.y),
        mix(mix(hash31(i + vec3(0.0, 0.0, 1.0)), hash31(i + vec3(1.0, 0.0, 1.0)), f.x), mix(hash31(i + vec3(0.0, 1.0, 1.0)), hash31(i + vec3(1.0, 1.0, 1.0)), f.x), f.y),
        f.z
    );
}

float fbm3(vec3 p)
{
    return vnoise(p) * 0.55 + vnoise(p * 2.1 + 17.0) * 0.3 + vnoise(p * 4.3 + 3.0) * 0.15;
}

void main()
{
    if (dot(vec4(slicePos, 1.0), SlicePlane) < 0.0)
    {
        discard;
    }

    vec4 color = texture(Sampler0, texCoord0);

    if (color.a < 0.1)
    {
        discard;
    }

    bool burning = false;

    if (DissolveParams.x > 0.0)
    {
        float value;

        if (DissolveParams.z > 1.5)
        {
            float luma = dot(color.rgb, vec3(0.299, 0.587, 0.114));

            value = (1.0 - luma) * 0.7 + fbm3(dissolvePos * DissolveParams.w) * 0.3;
        }
        else if (DissolveParams.z > 0.5)
        {
            value = (fbm3(dissolvePos * DissolveParams.w) - 0.2) / 0.6;
        }
        else
        {
            value = 1.0 - (dissolvePos.y - DissolveRange.x) / max(DissolveRange.y, 0.0001);
        }

        value = clamp(value, 0.0, 0.999);

        float threshold = DissolveParams.x * (1.0 + DissolveParams.y);

        if (value < threshold - DissolveParams.y)
        {
            discard;
        }

        burning = value < threshold;
    }

    color *= vertexColor * ColorModulator;

    if (PassMode == 1 && color.a < 0.999)
    {
        discard;
    }

    if (PassMode == 2 && color.a >= 0.999)
    {
        discard;
    }

    if (MaterialMask.x > 0.5)
    {
        float coord = MaterialMask.x > 1.5 ? localPos.x : localPos.y;
        float t = (coord - MaterialMask.z) / max(MaterialMask.w - MaterialMask.z, 0.0001);

        if (t > MaterialMask.y)
        {
            color.rgb *= 0.12;
        }
    }

    if (burning)
    {
        color.rgb = DissolveBurn.rgb;
    }
    else
    {
        color.rgb = mix(overlayColor.rgb, color.rgb, overlayColor.a);
        color *= lightMapColor;
    }

    fragColor = linear_fog(color, vertexDistance, FogStart, FogEnd, FogColor);
}
