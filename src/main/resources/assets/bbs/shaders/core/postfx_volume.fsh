#version 150


uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

uniform mat4 ScreenToWorld;
uniform mat4 BoxToWorld;
uniform mat4 WorldToBox;
uniform vec4 BoxSize;

in vec2 texCoord0;

out vec4 fragColor;

float inside(vec2 at)
{
    float depth = texture(Sampler1, at).r;

    if (depth >= 0.99999)
    {
        return 0.0;
    }

    vec4 place = ScreenToWorld * vec4(vec3(at, depth) * 2.0 - 1.0, 1.0);
    vec3 world = place.xyz / place.w;
    vec3 local = (WorldToBox * vec4(world, 1.0)).xyz;
    vec3 nearest = clamp(local, vec3(-BoxSize.x, 0.0, -BoxSize.z), BoxSize.xyz);

    float slack = 0.01 + length(world) * 0.001;
    float gap = max(length(mat3(BoxToWorld) * (local - nearest)) - slack, 0.0);

    if (BoxSize.w <= 0.0)
    {
        return gap > 0.0 ? 0.0 : 1.0;
    }

    float t = clamp(1.0 - gap / BoxSize.w, 0.0, 1.0);

    return t * t * (3.0 - 2.0 * t);
}

void main()
{
    fragColor = mix(texture(Sampler2, texCoord0), texture(Sampler0, texCoord0), inside(texCoord0));
}
