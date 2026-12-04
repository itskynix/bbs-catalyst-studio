package mchorse.bbs_mod.utils.clips;

public interface TimeWarping
{
    public float warpRate(float relative);

    public int warpFade();

    public boolean warpKeyed();

    public default boolean warpFreeze()
    {
        return false;
    }

    public long warpStamp();
}
