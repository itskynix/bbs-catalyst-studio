package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapScene;
import mchorse.bbs_mod.recap.RecapTravel;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.PlayerRespawnS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A change of dimension under Recap Studio: from the moment the game takes the new world in until
 * it is done with the respawn, the studio is not replaced by a loading screen.
 */
@Mixin(ClientPlayNetworkHandler.class)
public class RecapRespawnMixin
{
    @Inject(method = "onPlayerRespawn", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MinecraftClient;joinWorld(Lnet/minecraft/client/world/ClientWorld;)V"))
    private void bbs$beginWorldSwitch(PlayerRespawnS2CPacket packet, CallbackInfo info)
    {
        if (RecapScene.isActive() && MinecraftClient.getInstance().currentScreen instanceof UIScreen)
        {
            RecapTravel.setSwitching(true);
        }
    }

    @Inject(method = "onPlayerRespawn", at = @At("RETURN"))
    private void bbs$endWorldSwitch(PlayerRespawnS2CPacket packet, CallbackInfo info)
    {
        RecapTravel.setSwitching(false);
    }
}
