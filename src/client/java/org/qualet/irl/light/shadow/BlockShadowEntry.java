package org.qualet.irl.light.shadow;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.shape.VoxelShape;

public final class BlockShadowEntry
{
    public final BlockPos pos;
    public final VoxelShape shape;
    public final boolean cutout;

    public BlockShadowEntry(BlockPos pos, VoxelShape shape, boolean cutout)
    {
        this.pos = pos;
        this.shape = shape;
        this.cutout = cutout;
    }
}
