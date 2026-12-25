package mchorse.bbs_mod.forms.entities;

public enum RestChannel
{
    SITTING("sitting", 0F, 1F),
    LEAN("sit_lean", -1F, 1F),
    LEGS("sit_legs", -1F, 1F),
    LYING("lying", 0F, 1F),
    SIDE("lying_side", -2F, 2F);

    public final String id;
    public final float min;
    public final float max;

    private RestChannel(String id, float min, float max)
    {
        this.id = id;
        this.min = min;
        this.max = max;
    }
}
