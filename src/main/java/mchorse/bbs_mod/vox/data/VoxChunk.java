package mchorse.bbs_mod.vox.data;

import mchorse.bbs_mod.audio.BinaryChunk;

public class VoxChunk extends BinaryChunk
{
    public int chunks;

    public VoxChunk(String id, int size, int chunks)
    {
        super(id, size);

        this.chunks = chunks;
    }

    @Override
    public String toString()
    {
        return this.id;
    }
}
