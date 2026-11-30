package mchorse.bbs_mod.ui.utils;

public class BoneSelection
{
    private String bone = "";

    public String get()
    {
        return this.bone;
    }

    public void set(String picked)
    {
        this.bone = picked == null ? "" : picked;
    }

    public boolean isEmpty()
    {
        return this.bone.isEmpty();
    }
}
