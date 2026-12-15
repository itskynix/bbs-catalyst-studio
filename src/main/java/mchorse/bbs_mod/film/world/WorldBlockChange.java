package mchorse.bbs_mod.film.world;

import net.minecraft.block.BlockState;

public class WorldBlockChange
{
    public final int tick;
    public final int x;
    public final int y;
    public final int z;
    public final BlockState from;
    public final BlockState to;

    public WorldBlockChange(int tick, int x, int y, int z, BlockState from, BlockState to)
    {
        this.tick = tick;
        this.x = x;
        this.y = y;
        this.z = z;
        this.from = from;
        this.to = to;
    }
}
