package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.film.eye.PovGuiRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.DeathScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(DeathScreen.class)
public class PovDeathScreenMixin
{
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true, require = 0)
    private void onRenderBackground(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo info)
    {
        if (PovGuiRenderer.isDrawing())
        {
            info.cancel();
        }
    }
}
