package mchorse.bbs_mod.mixin.client.sodium;

import mchorse.bbs_mod.client.WorldBend;
import org.joml.FrustumIntersection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
//? if >=1.21
@Mixin(targets = "net.caffeinemc.mods.sodium.client.render.viewport.frustum.SimpleFrustum", remap = false)
//? if <1.21
/*@Mixin(targets = "me.jellysquid.mods.sodium.client.render.viewport.frustum.SimpleFrustum", remap = false)*/
public class WorldBendFrustumSodiumMixin
{
    @Inject(method = {"testAab", "testSection", "testSectionExpanded"}, at = @At("HEAD"), cancellable = true, remap = false, require = 1)
    private void bbs$keepBentSections(CallbackInfoReturnable<Boolean> info)
    {
        if (WorldBend.isActive())
        {
            info.setReturnValue(true);
        }
    }

    @Inject(method = "intersectAab", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private void bbs$keepBentRegions(CallbackInfoReturnable<Integer> info)
    {
        if (WorldBend.isActive())
        {
            info.setReturnValue(FrustumIntersection.INSIDE);
        }
    }
}
