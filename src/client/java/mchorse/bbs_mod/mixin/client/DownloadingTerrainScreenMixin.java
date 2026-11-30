package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.ui.dashboard.DashboardWarmup;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DownloadingTerrainScreen.class)
public class DownloadingTerrainScreenMixin
{
    @Inject(method = "close", at = @At("HEAD"), cancellable = true)
    private void waitForDashboard(CallbackInfo ci)
    {
        if (DashboardWarmup.shouldKeepLoading(MinecraftClient.getInstance()))
        {
            ci.cancel();
        }
    }
}
