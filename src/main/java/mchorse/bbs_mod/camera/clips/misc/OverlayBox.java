package mchorse.bbs_mod.camera.clips.misc;

public class OverlayBox
{
    public float x;
    public float y;
    public float w;
    public float h;

    public float unitWidth;

    public void set(float x, float y, float w, float h, float unitWidth)
    {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.unitWidth = unitWidth;
    }
}
