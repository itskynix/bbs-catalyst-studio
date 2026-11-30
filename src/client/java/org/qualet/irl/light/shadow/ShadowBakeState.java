package org.qualet.irl.light.shadow;

public final class ShadowBakeState
{
    private static boolean baking = false;

    private ShadowBakeState()
    {}

    public static void setBaking(boolean value)
    {
        baking = value;
    }

    public static boolean isBaking()
    {
        return baking;
    }
}
