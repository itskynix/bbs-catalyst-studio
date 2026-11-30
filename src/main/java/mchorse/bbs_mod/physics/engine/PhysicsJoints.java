package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.MotorSettings;
import com.github.stephengold.joltjni.SwingTwistConstraint;
import com.github.stephengold.joltjni.enumerate.EMotorState;

public final class PhysicsJoints
{
    private static final float SPRING_TOP_HZ = 12F;

    private static final float TIP_STIFFNESS = 0.4F;

    private PhysicsJoints()
    {}

    public static void tune(SwingTwistConstraint constraint, float stiffness, float damping, int index, int count)
    {
        tune(constraint, stiffness, damping, index, count, TIP_STIFFNESS);
    }

    public static void tune(SwingTwistConstraint constraint, float stiffness, float damping, int index, int count, float tip)
    {
        EMotorState state = stiffness > 0F ? EMotorState.Position : EMotorState.Off;

        constraint.setSwingMotorState(state);
        constraint.setTwistMotorState(state);

        if (stiffness > 0F)
        {
            float along = count <= 1 ? 0F : Math.min(Math.max(index, 0), count - 1) / (float) (count - 1);
            float falloff = 1F - (1F - Math.min(Math.max(tip, 0F), 1F)) * along;

            float frequency = (0.5F + stiffness * (SPRING_TOP_HZ - 0.5F)) * (float) Math.sqrt(falloff);

            float ratio = 0.25F + damping * 0.75F;

            for (MotorSettings motor : new MotorSettings[] {constraint.getSwingMotorSettings(), constraint.getTwistMotorSettings()})
            {
                motor.getSpringSettings().setFrequency(frequency);
                motor.getSpringSettings().setDamping(ratio);
            }
        }
    }

    public static void muscle(SwingTwistConstraint constraint, float strength, float damping)
    {
        EMotorState state = strength > 0F ? EMotorState.Position : EMotorState.Off;

        constraint.setSwingMotorState(state);
        constraint.setTwistMotorState(state);

        if (strength > 0F)
        {
            float frequency = 0.5F + strength * (SPRING_TOP_HZ - 0.5F);
            float ratio = 0.25F + damping * 0.75F;

            for (MotorSettings motor : new MotorSettings[] {constraint.getSwingMotorSettings(), constraint.getTwistMotorSettings()})
            {
                motor.getSpringSettings().setFrequency(frequency);
                motor.getSpringSettings().setDamping(ratio);
            }
        }
    }
}
