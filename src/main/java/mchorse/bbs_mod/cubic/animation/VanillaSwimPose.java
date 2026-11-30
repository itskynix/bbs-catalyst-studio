package mchorse.bbs_mod.cubic.animation;

import net.minecraft.util.math.MathHelper;

public class VanillaSwimPose
{
    private static final float PI = (float) Math.PI;
    private static final float TAU = PI * 2F;
    private static final float QUARTER_TURN = 1.5707964F;

    private static final float STROKE = 1.8707964F;
    private static final float LEFT_REACH = 5.012389F;
    private static final float RIGHT_REACH = 1.2707963F;

    private static final float CYCLE = 26F;
    private static final float SWEEP_END = 14F;
    private static final float REACH_END = 22F;

    private static final float KICK_DEPTH = 0.3F;
    private static final float KICK_RATE = 0.33333334F;

    public static void apply(VanillaBone rightArm, VanillaBone leftArm, VanillaBone rightLeg, VanillaBone leftLeg,
        float leaningPitch, float limbPhase, float handSwingProgress, boolean usingItem)
    {
        float phase = limbPhase % CYCLE;

        float rightWeight = handSwingProgress > 0F ? 0F : leaningPitch;
        float leftWeight = leaningPitch;

        if (!usingItem && rightArm != null && leftArm != null)
        {
            if (phase < SWEEP_END)
            {
                float sweep = STROKE * curve(phase) / curve(SWEEP_END);

                leftArm.pitch(lerpAngle(leftWeight, leftArm.pitch(), 0F));
                rightArm.pitch(MathHelper.lerp(rightWeight, rightArm.pitch(), 0F));
                leftArm.yaw(lerpAngle(leftWeight, leftArm.yaw(), PI));
                rightArm.yaw(MathHelper.lerp(rightWeight, rightArm.yaw(), PI));
                leftArm.roll(lerpAngle(leftWeight, leftArm.roll(), PI + sweep));
                rightArm.roll(MathHelper.lerp(rightWeight, rightArm.roll(), PI - sweep));
            }
            else if (phase < REACH_END)
            {
                float reach = (phase - SWEEP_END) / 8F;

                leftArm.pitch(lerpAngle(leftWeight, leftArm.pitch(), QUARTER_TURN * reach));
                rightArm.pitch(MathHelper.lerp(rightWeight, rightArm.pitch(), QUARTER_TURN * reach));
                leftArm.yaw(lerpAngle(leftWeight, leftArm.yaw(), PI));
                rightArm.yaw(MathHelper.lerp(rightWeight, rightArm.yaw(), PI));
                leftArm.roll(lerpAngle(leftWeight, leftArm.roll(), LEFT_REACH - STROKE * reach));
                rightArm.roll(MathHelper.lerp(rightWeight, rightArm.roll(), RIGHT_REACH + STROKE * reach));
            }
            else
            {
                float close = (phase - REACH_END) / 4F;

                leftArm.pitch(lerpAngle(leftWeight, leftArm.pitch(), QUARTER_TURN - QUARTER_TURN * close));
                rightArm.pitch(MathHelper.lerp(rightWeight, rightArm.pitch(), QUARTER_TURN - QUARTER_TURN * close));
                leftArm.yaw(lerpAngle(leftWeight, leftArm.yaw(), PI));
                rightArm.yaw(MathHelper.lerp(rightWeight, rightArm.yaw(), PI));
                leftArm.roll(lerpAngle(leftWeight, leftArm.roll(), PI));
                rightArm.roll(MathHelper.lerp(rightWeight, rightArm.roll(), PI));
            }
        }

        if (leftLeg != null)
        {
            leftLeg.pitch(MathHelper.lerp(leaningPitch, leftLeg.pitch(), KICK_DEPTH * MathHelper.cos(limbPhase * KICK_RATE + PI)));
        }

        if (rightLeg != null)
        {
            rightLeg.pitch(MathHelper.lerp(leaningPitch, rightLeg.pitch(), KICK_DEPTH * MathHelper.cos(limbPhase * KICK_RATE)));
        }
    }

    private static float curve(float phase)
    {
        return -65F * phase + phase * phase;
    }

    private static float lerpAngle(float delta, float from, float to)
    {
        float factor = (to - from) % TAU;

        if (factor < -PI) factor += TAU;
        if (factor >= PI) factor -= TAU;

        return from + delta * factor;
    }
}
