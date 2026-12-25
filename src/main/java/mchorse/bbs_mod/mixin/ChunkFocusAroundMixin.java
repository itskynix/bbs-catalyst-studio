package mchorse.bbs_mod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.network.ChunkFocus;
import net.minecraft.server.PlayerManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerManager.class)
public class ChunkFocusAroundMixin
{
    @WrapOperation(method = "sendToAround", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getX()D"), require = 0)
    private double bbs$focusX(ServerPlayerEntity player, Operation<Double> original)
    {
        Vec3d focus = ChunkFocus.get(player);

        return focus == null ? original.call(player) : focus.x;
    }

    @WrapOperation(method = "sendToAround", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getY()D"), require = 0)
    private double bbs$focusY(ServerPlayerEntity player, Operation<Double> original)
    {
        Vec3d focus = ChunkFocus.get(player);

        return focus == null ? original.call(player) : focus.y;
    }

    @WrapOperation(method = "sendToAround", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/network/ServerPlayerEntity;getZ()D"), require = 0)
    private double bbs$focusZ(ServerPlayerEntity player, Operation<Double> original)
    {
        Vec3d focus = ChunkFocus.get(player);

        return focus == null ? original.call(player) : focus.z;
    }
}
