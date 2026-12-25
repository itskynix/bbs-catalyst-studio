package mchorse.bbs_mod.mixin.client;

import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.film.UIFilmPanel;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.film.ClimbSession;
import mchorse.bbs_mod.film.PushSession;
import mchorse.bbs_mod.film.SeatSession;
import mchorse.bbs_mod.film.VehicleRide;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class KeyboardInputMixin
{
    private static float getMovementMultiplier(boolean positive, boolean negative)
    {
        return positive == negative ? 0F : (positive ? 1F : -1F);
    }

    private static boolean isBoundKeyDown(KeyBinding binding)
    {
        InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);

        if (key.getCode() == GLFW.GLFW_KEY_UNKNOWN)
        {
            return false;
        }

        if (key.getCategory() == InputUtil.Type.MOUSE)
        {
            return GLFW.glfwGetMouseButton(Window.getWindow(), key.getCode()) == GLFW.GLFW_PRESS;
        }

        return key.getCategory() == InputUtil.Type.KEYSYM && Window.isKeyPressed(key.getCode());
    }

    @Inject(method = "tick", at = @At("RETURN"))
    public void onTick(boolean slowDown, float slowDownFactor, CallbackInfo info)
    {
        if (WorldFreeCam.isActive() || VehicleRide.isActive() || SeatSession.isActive() || ClimbSession.isActive() || PushSession.isActive())
        {
            KeyboardInput idle = (KeyboardInput) (Object) this;

            idle.pressingForward = idle.pressingBack = idle.pressingLeft = idle.pressingRight = false;
            idle.movementForward = idle.movementSideways = 0F;
            idle.jumping = idle.sneaking = false;

            return;
        }

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (!(menu instanceof UIDashboard dashboard) || !(dashboard.getPanels().panel instanceof UIFilmPanel filmPanel))
        {
            return;
        }

        if (!filmPanel.getController().canControl())
        {
            return;
        }

        KeyboardInput input = (KeyboardInput) (Object) this;
        GameOptions options = MinecraftClient.getInstance().options;

        input.pressingForward = isBoundKeyDown(options.forwardKey);
        input.pressingBack = isBoundKeyDown(options.backKey);
        input.pressingLeft = isBoundKeyDown(options.leftKey);
        input.pressingRight = isBoundKeyDown(options.rightKey);
        input.movementForward = getMovementMultiplier(input.pressingForward, input.pressingBack);
        input.movementSideways = getMovementMultiplier(input.pressingLeft, input.pressingRight);
        input.jumping = isBoundKeyDown(options.jumpKey);
        input.sneaking = isBoundKeyDown(options.sneakKey);

        options.sprintKey.setPressed(isBoundKeyDown(options.sprintKey));

        if (slowDown)
        {
            input.movementSideways *= slowDownFactor;
            input.movementForward *= slowDownFactor;
        }
    }
}
