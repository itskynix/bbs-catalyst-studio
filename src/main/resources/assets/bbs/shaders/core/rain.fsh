#version 150

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

uniform vec4 Settings;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const vec2 TAPS[8] = vec2[8](
    vec2(1.0, 0.0), vec2(-1.0, 0.0), vec2(0.0, 1.0), vec2(0.0, -1.0),
    vec2(0.7, 0.7), vec2(-0.7, 0.7), vec2(0.7, -0.7), vec2(-0.7, -0.7)
);

float linear(float depth)
{
    float near = 0.05;
    float z = depth * 2.0 - 1.0;

    return 2.0 * near * Settings.y / (Settings.y + near - z * (Settings.y - near));
}

float shape()
{
    if (vertexColor.r < 0.25)
    {
        float across = 1.0 - abs(texCoord0.x * 2.0 - 1.0);
        float along = smoothstep(0.0, 0.08, texCoord0.y) * (1.0 - texCoord0.y);

        return smoothstep(0.0, 0.7, across) * along * 1.4;
    }

    float radius = length(texCoord0 * 2.0 - 1.0);

    if (vertexColor.r < 0.75)
    {
        return smoothstep(0.55, 0.8, radius) * (1.0 - smoothstep(0.8, 1.0, radius));
    }

    return 1.0 - smoothstep(0.5, 1.0, radius);
}

void main()
{
    vec2 size = vec2(textureSize(Sampler0, 0));
    vec2 at = gl_FragCoord.xy / size;
    float alpha = vertexColor.a * shape();

    if (Settings.z > 0.5)
    {
        float scene = texture(Sampler1, at).r;

        if (scene < 0.99999)
        {
            alpha *= smoothstep(-0.02, 0.02, linear(scene) - linear(gl_FragCoord.z));
        }
    }

    if (alpha < 0.003)
    {
        discard;
    }

    vec2 aspect = vec2(size.y / size.x, 1.0);
    vec3 around = texture(Sampler0, at).rgb;
    vec3 glow = around;

    for (int i = 0; i < 8; i++)
    {
        vec3 close = texture(Sampler0, at + TAPS[i] * aspect * 0.015).rgb;
        vec3 wide = texture(Sampler0, at + TAPS[i] * aspect * 0.06).rgb;

        around += close + wide;
        glow = max(glow, max(close, wide * 0.8));
    }

    around /= 17.0;

    vec3 color = vec3(0.82, 0.90, 1.0) * Settings.x + around * 0.75 + glow * 0.45;

    fragColor = vec4(min(color, vec3(1.0)), clamp(alpha, 0.0, 1.0));
}
