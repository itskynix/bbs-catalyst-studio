package mchorse.bbs_mod.climb;

public enum ClimbChannel
{
    WEIGHT, OUT, UP, SIDE, TURN, SINK, PITCH, ROLL, NOD, GLANCE, LOOSE, STRAIN, REST,
    RIGHT_HAND, RIGHT_HAND_SIDE, RIGHT_HAND_UP, RIGHT_HAND_OUT,
    LEFT_HAND, LEFT_HAND_SIDE, LEFT_HAND_UP, LEFT_HAND_OUT,
    RIGHT_FOOT_SIDE, RIGHT_FOOT_UP, RIGHT_FOOT_OUT, RIGHT_KNEE,
    LEFT_FOOT_SIDE, LEFT_FOOT_UP, LEFT_FOOT_OUT, LEFT_KNEE;

    public static final int COUNT = values().length;

    public ClimbChannel of(boolean right)
    {
        int shift = this.ordinal() >= RIGHT_FOOT_SIDE.ordinal() ? LEFT_FOOT_SIDE.ordinal() - RIGHT_FOOT_SIDE.ordinal() : LEFT_HAND.ordinal() - RIGHT_HAND.ordinal();

        return right ? this : values()[this.ordinal() + shift];
    }
}
