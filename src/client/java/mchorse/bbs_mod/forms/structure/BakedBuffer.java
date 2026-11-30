package mchorse.bbs_mod.forms.structure;

import java.nio.ByteBuffer;

public record BakedBuffer(ByteBuffer data, int vertexCount)
{
    public static final int STRIDE = 32;
}
