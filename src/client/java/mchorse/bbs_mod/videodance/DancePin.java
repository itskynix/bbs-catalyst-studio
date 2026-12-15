package mchorse.bbs_mod.videodance;

public class DancePin
{
    public static final int[] JOINTS = {0, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16};

    public final float[] x = new float[DanceFrame.JOINTS];
    public final float[] y = new float[DanceFrame.JOINTS];
    public final boolean[] touched = new boolean[DanceFrame.JOINTS];
    public final boolean[] hidden = new boolean[DanceFrame.JOINTS];

    public DancePin copy()
    {
        DancePin pin = new DancePin();

        System.arraycopy(this.x, 0, pin.x, 0, this.x.length);
        System.arraycopy(this.y, 0, pin.y, 0, this.y.length);
        System.arraycopy(this.touched, 0, pin.touched, 0, this.touched.length);
        System.arraycopy(this.hidden, 0, pin.hidden, 0, this.hidden.length);

        return pin;
    }

    public static DancePin standing(float centre)
    {
        DancePin pin = new DancePin();
        float[][] shape = {
            {0, 0F, 0.22F},
            {5, -0.045F, 0.32F}, {6, 0.045F, 0.32F},
            {7, -0.085F, 0.43F}, {8, 0.085F, 0.43F},
            {9, -0.105F, 0.54F}, {10, 0.105F, 0.54F},
            {11, -0.03F, 0.54F}, {12, 0.03F, 0.54F},
            {13, -0.035F, 0.68F}, {14, 0.035F, 0.68F},
            {15, -0.04F, 0.82F}, {16, 0.04F, 0.82F}
        };

        for (float[] joint : shape)
        {
            pin.x[(int) joint[0]] = centre + joint[1] * 0.5625F;
            pin.y[(int) joint[0]] = joint[2];
        }

        return pin;
    }

    public float[] box(float width, float height)
    {
        float left = Float.MAX_VALUE;
        float top = Float.MAX_VALUE;
        float right = -Float.MAX_VALUE;
        float bottom = -Float.MAX_VALUE;

        for (int joint : JOINTS)
        {
            if (this.hidden[joint])
            {
                continue;
            }

            left = Math.min(left, this.x[joint] * width);
            top = Math.min(top, this.y[joint] * height);
            right = Math.max(right, this.x[joint] * width);
            bottom = Math.max(bottom, this.y[joint] * height);
        }

        float tall = bottom - top;
        float wide = right - left;

        return new float[] {left - wide * 0.1F, top - tall * 0.12F, right + wide * 0.1F, bottom + tall * 0.06F, 1F};
    }
}
