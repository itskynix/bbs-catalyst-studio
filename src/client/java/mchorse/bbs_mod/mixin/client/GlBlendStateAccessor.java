package mchorse.bbs_mod.mixin.client;

import net.minecraft.client.gl.GlBlendState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(GlBlendState.class)
public interface GlBlendStateAccessor
{
    @Accessor("activeBlendState")
    static GlBlendState bbs$getActive()
    {
        throw new AssertionError();
    }

    @Accessor("activeBlendState")
    static void bbs$setActive(GlBlendState state)
    {
        throw new AssertionError();
    }
}
