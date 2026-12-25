package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import mchorse.bbs_mod.network.ChunkFocus;
import net.minecraft.server.network.ServerPlayerEntity;
//? if >=1.21 {
/*import net.minecraft.server.world.ServerChunkLoadingManager;
*///?} else {
import net.minecraft.server.world.ThreadedAnvilChunkStorage;
//?}
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

//? if >=1.21 {
/*@Mixin(ServerChunkLoadingManager.class)
*///?} else {
@Mixin(ThreadedAnvilChunkStorage.class)
//?}
public class ChunkFocusStorageMixin
{
    @ModifyExpressionValue(method = {"updateWatchedSection", "updatePosition", "handlePlayerAddedOrRemoved"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/ChunkSectionPos;from(Lnet/minecraft/world/entity/EntityLike;)Lnet/minecraft/util/math/ChunkSectionPos;"), require = 0)
    private ChunkSectionPos bbs$focusSection(ChunkSectionPos original, @Local(argsOnly = true) ServerPlayerEntity player)
    {
        return ChunkFocus.section(player, original);
    }

    @ModifyExpressionValue(method = "sendWatchPackets(Lnet/minecraft/server/network/ServerPlayerEntity;)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getChunkPos()Lnet/minecraft/util/math/ChunkPos;"), require = 0)
    private ChunkPos bbs$focusCenter(ChunkPos original, @Local(argsOnly = true) ServerPlayerEntity player)
    {
        return ChunkFocus.chunk(player, original);
    }
}
