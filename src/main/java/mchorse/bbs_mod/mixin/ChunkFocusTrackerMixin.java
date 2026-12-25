package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mchorse.bbs_mod.network.ChunkFocus;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=1.21 {
/*@Mixin(targets = "net.minecraft.server.world.ServerChunkLoadingManager$EntityTracker")
*///?} else {
@Mixin(targets = "net.minecraft.server.world.ThreadedAnvilChunkStorage$EntityTracker")
//?}
public class ChunkFocusTrackerMixin
{
    @ModifyExpressionValue(method = "updateTrackedStatus(Lnet/minecraft/server/network/ServerPlayerEntity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getPos()Lnet/minecraft/util/math/Vec3d;"), require = 0)
    private Vec3d bbs$focusPosition(Vec3d original, @Local(argsOnly = true) ServerPlayerEntity player)
    {
        Vec3d focus = ChunkFocus.get(player);

        return focus == null ? original : focus;
    }
}
