package mchorse.bbs_mod.film;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.forms.entities.HandHold;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Vec3d;

public final class PressSession
{
    private static final int PRESS = (int) HandHold.REACH_TICKS;
    private static final int LET_GO = PRESS + 5;
    private static final double REACH = 2.1D;
    private static final double SHOULDER = 1.35D;

    private static PressSession session;
    private static boolean spent;

    private final BlockHitResult hit;
    private final boolean right;
    private int ticks;

    private PressSession(BlockHitResult hit, boolean right)
    {
        this.hit = hit;
        this.right = right;
    }

    public static boolean isActive()
    {
        return session != null;
    }

    public static boolean onUse()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (session != null)
        {
            return true;
        }

        if (!BBSSettings.recordingHands.get() || mc.player == null || mc.world == null || mc.currentScreen != null || mc.interactionManager == null || mc.player.isSpectator()
            || !(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK || !PressPoint.isPressable(mc.world.getBlockState(hit.getBlockPos())))
        {
            return false;
        }

        if (spent)
        {
            return true;
        }

        boolean main = mc.player.getMainHandStack().isEmpty();
        boolean off = mc.player.getOffHandStack().isEmpty();

        if (!main && !off || mc.player.shouldCancelInteraction() && !(main && off) || !isNear(mc, hit) || OpenableAnimator.target() == null)
        {
            return false;
        }

        session = new PressSession(hit, main);
        spent = true;

        return true;
    }

    private static boolean isNear(MinecraftClient mc, BlockHitResult hit)
    {
        Vec3d shoulder = mc.player.getPos().add(0D, SHOULDER, 0D);

        return hit.getPos().squaredDistanceTo(shoulder) < REACH * REACH;
    }

    static String token()
    {
        return session == null || session.ticks > LET_GO ? null : HandHold.block(session.hit.getBlockPos());
    }

    static boolean isRight()
    {
        return session != null && session.right;
    }

    static void tick(MinecraftClient mc)
    {
        if (!mc.options.useKey.isPressed())
        {
            spent = false;
        }

        PressSession current = session;

        if (current == null)
        {
            return;
        }

        if (mc.player == null || mc.world == null || mc.interactionManager == null || current.ticks >= LET_GO || current.ticks < PRESS && !isNear(mc, current.hit))
        {
            session = null;

            return;
        }

        current.ticks += 1;

        if (current.ticks == PRESS)
        {
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, current.hit);
        }
    }
}
