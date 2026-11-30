package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.recap.RecapRecorder;
import mchorse.bbs_mod.ui.recap.RecapQuitScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Leaving the world from the pause menu while a recording is unsaved asks first: leaving then
 * throws the recording away; staying closes the question and nothing else.
 */
@Mixin(GameMenuScreen.class)
public abstract class RecapQuitMixin
{
    @Shadow
    private void disconnect()
    {}

    @Inject(method = "disconnect", at = @At("HEAD"), cancellable = true)
    private void bbs$askBeforeLosingTheRecording(CallbackInfo info)
    {
        if (RecapRecorder.getState() == RecapRecorder.State.IDLE)
        {
            return;
        }

        info.cancel();

        MinecraftClient client = MinecraftClient.getInstance();
        Screen menu = (Screen) (Object) this;

        client.setScreen(new RecapQuitScreen((leave) ->
        {
            if (leave)
            {
                /* Discarded first, so leaving has nothing to save and does not ask again */
                RecapRecorder.cancel();
                this.disconnect();
            }
            else
            {
                client.setScreen(menu);
            }
        }));
    }
}
