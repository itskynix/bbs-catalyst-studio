package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mchorse.bbs_mod.network.ChunkFocus;
import net.minecraft.server.network.ChunkDataSender;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ChunkDataSender.class)
public class ChunkFocusSenderMixin
{
    @ModifyExpressionValue(method = "sendChunkBatches", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;"), require = 0)
    private ChunkPos bbs$focusBatch(ChunkPos original, @Local(argsOnly = true) ServerPlayerEntity player)
    {
        return ChunkFocus.chunk(player, original);
    }
}
