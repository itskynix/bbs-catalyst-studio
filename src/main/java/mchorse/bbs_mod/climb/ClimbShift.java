package mchorse.bbs_mod.climb;

public record ClimbShift(boolean right, int corner, float rightHand, float leftHand, float grip)
{
    public static final int STRAIGHT = 0;
    public static final int INNER = 1;
    public static final int OUTER = 2;
    public static final int LOST = 3;

    public float own()
    {
        return this.right ? 1F : -1F;
    }

    public float hand(boolean right)
    {
        return right ? this.rightHand : this.leftHand;
    }
}
