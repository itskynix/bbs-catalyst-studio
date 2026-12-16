package mchorse.bbs_mod.videodance;

public class DanceFrame
{
    public static final int JOINTS = 17;

    public final float[] x = new float[JOINTS];
    public final float[] y = new float[JOINTS];
    public final float[] z = new float[JOINTS];
    public final float[] depthConfidence = new float[JOINTS];
    public DanceMasks.Sample surface;
    public final float[] score = new float[JOINTS];
    public final boolean[] valid = new boolean[JOINTS];

    public float[] box;
    public boolean found;
    public boolean cut;
    public float width;
    public float height;
}
