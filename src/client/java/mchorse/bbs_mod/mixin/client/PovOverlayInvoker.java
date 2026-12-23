package mchorse.bbs_mod.mixin.client;

import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(InGameOverlayRenderer.class)
public interface PovOverlayInvoker
{
    @Invoker("renderFireOverlay")
    static void bbs$renderFireOverlay(MinecraftClient client, MatrixStack matrices)
    {
        throw new AssertionError();
    }

    @Invoker("getInWallBlockState")
    static BlockState bbs$getInWallBlockState(PlayerEntity player)
    {
        throw new AssertionError();
    }
}
