package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.film.VehicleRide;
import mchorse.bbs_mod.recap.RecapTravel;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The structure wand takes the mouse buttons here, before the game decides what a click means:
 * this is the one place a click passes through whether it lands on a block, an entity or the air,
 * and the wand must act the same on all three.
 */
@Mixin(MinecraftClient.class)
public class MinecraftClientMixin
{
    @Shadow
    public Screen currentScreen;

    /* Recap Studio stays on screen through a change of dimension: the game puts up a progress screen
     * as it takes the new world in and a terrain screen after it, either of which would close it */
    @Inject(method = "setScreen", at = @At("HEAD"), cancellable = true)
    private void bbs$keepRecapOpenOnDimensionChange(Screen screen, CallbackInfo ci)
    {
        if (RecapTravel.isSwitching() && this.currentScreen instanceof UIScreen
            && (screen == null || screen instanceof ProgressScreen || screen instanceof DownloadingTerrainScreen))
        {
            ci.cancel();
        }
    }

    @Inject(method = "getWindowTitle", at = @At("RETURN"), cancellable = true)
    private void bbs$appendStage(CallbackInfoReturnable<String> info)
    {
        String suffix = mchorse.bbs_mod.dev.DevStageBadge.windowSuffix();

        if (!suffix.isEmpty())
        {
            info.setReturnValue(info.getReturnValue() + " " + suffix);
        }
    }

    /* The physics and gravity guns take the clicks before the game breaks, places or hits anything */
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    public void physicsToolAttack(CallbackInfoReturnable<Boolean> cir)
    {
        if (mchorse.bbs_mod.physics.InWorldPhysicsTool.onAttack())
        {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    public void physicsToolUse(CallbackInfo ci)
    {
        if (mchorse.bbs_mod.physics.InWorldPhysicsTool.onUse() || mchorse.bbs_mod.film.OpenableAnimator.onUse())
        {
            ci.cancel();
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    public void physicsToolBreak(boolean breaking, CallbackInfo ci)
    {
        if (mchorse.bbs_mod.physics.InWorldPhysicsTool.blocksBreaking())
        {
            ci.cancel();
        }
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    public void wandAttack(CallbackInfoReturnable<Boolean> cir)
    {
        if (StructureWand.onAttack() || mchorse.bbs_mod.nav.NavigationWandController.onAttack())
        {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    public void wandUse(CallbackInfo ci)
    {
        if (StructureWand.onUse() || mchorse.bbs_mod.nav.NavigationWandController.onUse())
        {
            ci.cancel();
        }
    }

    /* A vehicle in a film takes the right click on its doors and seats, and every click while seated */
    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    public void vehicleUse(CallbackInfo ci)
    {
        if (VehicleRide.onUse())
        {
            ci.cancel();
        }
    }

    /* The player stands still while the free camera flies: its clicks do not reach the world */
    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    public void freeCamAttack(CallbackInfoReturnable<Boolean> cir)
    {
        if (WorldFreeCam.isActive())
        {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    public void freeCamUse(CallbackInfo ci)
    {
        if (WorldFreeCam.isActive())
        {
            ci.cancel();
        }
    }

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    public void freeCamBreak(boolean breaking, CallbackInfo ci)
    {
        if (WorldFreeCam.isActive())
        {
            ci.cancel();
        }
    }
}
