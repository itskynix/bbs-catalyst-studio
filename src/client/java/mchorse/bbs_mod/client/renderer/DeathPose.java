package mchorse.bbs_mod.client.renderer;

import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;

public class DeathPose
{
    public static float angle(int deathTime, float tickDelta)
    {
        if (deathTime <= 0)
        {
            return 0F;
        }

        float progress = (deathTime + tickDelta - 1F) / 20F * 1.6F;

        return Math.min(MathHelper.sqrt(progress), 1F) * 90F;
    }

    public static void apply(MatrixStack matrices, int deathTime, float tickDelta)
    {
        float angle = angle(deathTime, tickDelta);

        if (angle != 0F)
        {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(angle));
        }
    }
}
