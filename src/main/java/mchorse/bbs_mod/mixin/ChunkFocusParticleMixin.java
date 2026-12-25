package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mchorse.bbs_mod.network.ChunkFocus;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerWorld.class)
public class ChunkFocusParticleMixin
{
    @ModifyExpressionValue(method = "sendToPlayerIfNearby", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getBlockPos()Lnet/minecraft/util/math/BlockPos;"), require = 0)
    private BlockPos bbs$focusParticles(BlockPos original, @Local(argsOnly = true) ServerPlayerEntity player)
    {
        Vec3d focus = ChunkFocus.get(player);

        return focus == null ? original : BlockPos.ofFloored(focus);
    }
}
