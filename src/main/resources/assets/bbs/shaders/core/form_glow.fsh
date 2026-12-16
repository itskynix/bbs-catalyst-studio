#version 150

uniform sampler2D Sampler0;
uniform vec4 Params;
uniform vec2 Direction;
uniform vec3 Tint;

in vec2 texCoord0;

out vec4 fragColor;

vec4 source(vec2 uv)
{
    vec4 c = texture(Sampler0, uv);

    if (Params.x < 0.5)
    {
        vec3 lit = mix(c.rgb * Tint, Tint * c.a, Params.z);

        return vec4(lit, c.a);
    }

    return c;
}

void main()
{
    if (Params.x > 1.5)
    {
        vec4 c = texture(Sampler0, texCoord0);

        fragColor = vec4(c.rgb * Params.y, 1.0);

        return;
    }

    vec4 sum = vec4(0.0);
    float total = 0.0;

    for (int i = -7; i <= 7; i++)
    {
        float w = exp(-float(i * i) / 18.0);

        sum += source(texCoord0 + Direction * float(i)) * w;
        total += w;
    }

    fragColor = sum / total;
}
