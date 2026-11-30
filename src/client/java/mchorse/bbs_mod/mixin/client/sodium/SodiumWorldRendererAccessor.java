package mchorse.bbs_mod.mixin.client.sodium;

import me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer;
import me.jellysquid.mods.sodium.client.render.chunk.RenderSectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(SodiumWorldRenderer.class)
public interface SodiumWorldRendererAccessor
{
    @Accessor(value = "renderSectionManager", remap = false)
    public RenderSectionManager bbs$getRenderSectionManager();
}

