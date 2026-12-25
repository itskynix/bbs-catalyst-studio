package mchorse.bbs_mod.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import mchorse.bbs_mod.film.EmoteMenu;
import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.forms.structure.StructureWand;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.camera.WorldFreeCam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.network.ClientPlayerEntity;
import org.joml.Vector2d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin
{
    @Shadow
    private double cursorDeltaX;

    @Shadow
    private double cursorDeltaY;

    @Shadow
    public boolean isCursorLocked()
    {
        return false;
    }

    @Inject(method = "updateMouse", at = @At("HEAD"), cancellable = true)
    public void freeCamLook(CallbackInfo ci)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!WorldFreeCam.isActive() || mc.currentScreen != null)
        {
            return;
        }

        if (this.isCursorLocked() && mc.isWindowFocused())
        {
            double sensitivity = mc.options.getMouseSensitivity().getValue() * 0.6D + 0.2D;
            double scale = sensitivity * sensitivity * sensitivity * 8D;

            WorldFreeCam.INSTANCE.look(this.cursorDeltaX * scale, this.cursorDeltaY * scale);
        }

        this.cursorDeltaX = 0D;
        this.cursorDeltaY = 0D;

        ci.cancel();
    }

    @WrapOperation(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/network/ClientPlayerEntity;changeLookDirection(DD)V"))
    public void restingLook(ClientPlayerEntity player, double x, double y, Operation<Void> original)
    {
        if (EmoteMenu.look(x, MinecraftClient.getInstance().options.getInvertYMouse().getValue() ? -y : y))
        {
            return;
        }

        Vector2d look = SeatSession.turnLook(x, y);

        original.call(player, look.x, look.y);
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    public void freeCamScroll(long window, double horizontal, double vertical, CallbackInfo ci)
    {
        if (window == Window.getWindow() && WorldFreeCam.isActive() && MinecraftClient.getInstance().currentScreen == null)
        {
            WorldFreeCam.INSTANCE.scroll(vertical);

            ci.cancel();
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"))
    public void mouseScroll(long window, double horizontal, double vertical, CallbackInfo ci)
    {
        if (window == Window.getWindow())
        {
            Window.setVerticalScroll((int) vertical);
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    public void physicsToolScroll(long window, double horizontal, double vertical, CallbackInfo ci)
    {
        if (window == Window.getWindow() && mchorse.bbs_mod.physics.InWorldPhysicsTool.onScroll(vertical))
        {
            ci.cancel();
        }
    }

    @Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
    public void wandScroll(long window, double horizontal, double vertical, CallbackInfo ci)
    {
        if (window == Window.getWindow() && (ClimbSession.onScroll(vertical) || SeatSession.onScroll(vertical) || StructureWand.onScroll(vertical) || mchorse.bbs_mod.nav.NavigationWandController.onScroll(vertical)))
        {
            ci.cancel();
        }
    }
}
