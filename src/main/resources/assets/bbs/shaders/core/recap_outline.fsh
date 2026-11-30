#version 150

uniform sampler2D Sampler0;

uniform vec4 ColorModulator;
uniform vec4 HighlightColor;

in vec2 texCoord0;
in vec4 vertexColor;

out vec4 fragColor;

const int R = 2;

bool covered(ivec2 p, ivec2 size)
{
    if (p.x < 0 || p.y < 0 || p.x >= size.x || p.y >= size.y)
    {
        return false;
    }

    return texelFetch(Sampler0, p, 0).a > 0.1;
}

/* One line around the whole silhouette: only the pixels outside it, near it */
void main()
{
    ivec2 size = textureSize(Sampler0, 0);
    ivec2 p = ivec2(texCoord0 * vec2(size));

    if (covered(p, size))
    {
        discard;
    }

    for (int dx = -R; dx <= R; dx++)
    {
        for (int dy = -R; dy <= R; dy++)
        {
            if (dx * dx + dy * dy <= R * R + 1 && covered(p + ivec2(dx, dy), size))
            {
                fragColor = HighlightColor * ColorModulator;

                return;
            }
        }
    }

    discard;
}
