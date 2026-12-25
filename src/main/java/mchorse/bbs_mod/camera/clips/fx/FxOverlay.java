package mchorse.bbs_mod.camera.clips.fx;

import mchorse.bbs_mod.shadergraph.ShaderGraphFrame;

public class FxOverlay
{
    public static final int GRADE = 1;
    public static final int VHS = 2;
    public static final int VINTAGE = 3;
    public static final int RADIAL_BLUR = 4;
    public static final int LENS_DIRT = 5;
    public static final int DUST = 6;
    public static final int LIGHT_LEAK = 7;
    public static final int CHROMATIC = 8;
    public static final int FISH_EYE = 9;
    public static final int HEAT = 10;
    public static final int VIGNETTE = 11;
    public static final int LETTERBOX = 12;
    public static final int GRAIN = 13;
    public static final int EYE = 14;
    public static final int MOTION_BLUR = 15;
    public static final int LENS_DISTORTION = 16;
    public static final int SCREEN_SHAKE = 17;
    public static final int WORLD_WOBBLE = 18;
    public static final int RIPPLE = 19;

    public static final int TRANSFORM = 23;

    public static final int DEPTH_OF_FIELD = 20;

    public static final int WORLD_BEND = 24;

    public static final int RAIN = 25;

    public static final int LIBRARY = 30;

    public static final int SHADER_GRAPH = 40;

    public static final int PARAMS = 24;

    public final int kind;
    public final float[] params = new float[PARAMS];

    public ShaderGraphFrame graph;
    public RainClip source;
    public float tick;

    public FxOverlay(int kind)
    {
        this.kind = kind;
    }

    public FxOverlay set(int index, double value)
    {
        this.params[index] = (float) value;

        return this;
    }

    public FxOverlay rgb(int index, int color)
    {
        this.params[index] = ((color >> 16) & 0xFF) / 255F;
        this.params[index + 1] = ((color >> 8) & 0xFF) / 255F;
        this.params[index + 2] = (color & 0xFF) / 255F;

        return this;
    }
}
