#version 150

uniform sampler2D DiffuseSampler;
uniform float Offset;

in vec2 texCoord;
in vec2 oneTexel;

out vec4 fragColor;

void main() {
    vec2 h = oneTexel * 0.5 * Offset;

    vec3 sum = texture(DiffuseSampler, texCoord + vec2(-h.x * 2.0, 0.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x * 2.0, 0.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(0.0, -h.y * 2.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(0.0, h.y * 2.0)).rgb;
    sum += texture(DiffuseSampler, texCoord + vec2(-h.x, h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x, h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(h.x, -h.y)).rgb * 2.0;
    sum += texture(DiffuseSampler, texCoord + vec2(-h.x, -h.y)).rgb * 2.0;

    fragColor = vec4(sum / 12.0, 1.0);
}
