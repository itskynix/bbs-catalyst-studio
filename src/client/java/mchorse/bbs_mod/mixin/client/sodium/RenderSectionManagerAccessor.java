package mchorse.bbs_mod.mixin.client.sodium;

import me.jellysquid.mods.sodium.client.render.chunk.ChunkRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import me.jellysquid.mods.sodium.client.render.chunk.region.RenderRegionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderSectionManager.class)
public interface RenderSectionManagerAccessor
{
    @Accessor(value = "chunkRenderer", remap = false)
    public ChunkRenderer bbs$getChunkRenderer();

    @Accessor(value = "regions", remap = false)
    public RenderRegionManager bbs$getRegions();
}

