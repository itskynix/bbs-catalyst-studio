package mchorse.bbs_mod.cubic.weld;

public class ModelWeld
{
    public final String sourceBone;
    public final String sourceFace;
    public final String targetBone;
    public final String targetFace;

    public final float maxAngle;

    public final float seamFalloff;

    public final float parentShare;

    public final boolean twist;

    public final boolean smooth;

    public ModelWeld(String sourceBone, String sourceFace, String targetBone, String targetFace, float maxAngle, float seamFalloff, float parentShare, boolean twist, boolean smooth)
    {
        this.sourceBone = sourceBone;
        this.sourceFace = sourceFace;
        this.targetBone = targetBone;
        this.targetFace = targetFace;
        this.maxAngle = maxAngle;
        this.seamFalloff = seamFalloff;
        this.parentShare = parentShare;
        this.twist = twist;
        this.smooth = smooth;
    }
}
