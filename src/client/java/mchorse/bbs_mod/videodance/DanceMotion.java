package mchorse.bbs_mod.videodance;

import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Arrays;

public class DanceMotion
{
    public static final String[] BONES = {
        "anchor", "body", "low_body", "head",
        "left_arm", "low_left_arm", "right_arm", "low_right_arm",
        "left_leg", "low_left_leg", "right_leg", "low_leg_right"
    };

    public final Vector3f[][] rotations;
    public final Vector3f[] anchor;
    public final boolean[] cut;
    final boolean[] manual;
    public final Vector3d[][] points;
    public double originX = Double.NaN;
    public double originDistance = Double.NaN;

    public DanceMotion(int length)
    {
        this.rotations = new Vector3f[length][BONES.length];
        this.anchor = new Vector3f[length];
        this.cut = new boolean[length];
        this.manual = new boolean[length];
        this.points = new Vector3d[length][5];
    }

    DanceMotion copyForContacts()
    {
        DanceMotion copy = new DanceMotion(this.length());

        for (int i = 0; i < this.length(); i++)
        {
            copy.cut[i] = this.cut[i];
            copy.anchor[i] = new Vector3f(this.anchor[i]);
            System.arraycopy(this.rotations[i], 0, copy.rotations[i], 0, BONES.length);

            for (int j = 0; j < this.points[i].length; j++)
            {
                copy.points[i][j] = new Vector3d(this.points[i][j]);
            }
        }

        return copy;
    }

    public boolean[] keyframes(double degrees, double distance)
    {
        boolean[] keep = new boolean[this.length()];

        if (degrees <= 0D)
        {
            Arrays.fill(keep, true);

            return keep;
        }

        int from = 0;

        for (int i = 1; i < this.length(); i++)
        {
            if (i == this.length() - 1 || this.cut[i] || this.cut[i + 1] || this.manual[i])
            {
                keep[from] = true;
                keep[i] = true;
                this.split(keep, from, i, Math.toRadians(degrees), distance);
                from = i;
            }
        }

        keep[0] = true;

        return keep;
    }

    private void split(boolean[] keep, int from, int to, double angle, double distance)
    {
        double worst = 1D;
        int index = -1;

        for (int i = from + 1; i < to; i++)
        {
            float factor = (i - from) / (float) (to - from);
            double error = new Vector3f(this.anchor[from]).lerp(this.anchor[to], factor).distance(this.anchor[i]) / distance;

            for (int bone = 0; bone < BONES.length; bone++)
            {
                Vector3f between = new Vector3f(this.rotations[from][bone]).lerp(this.rotations[to][bone], factor);

                error = Math.max(error, between.distance(this.rotations[i][bone]) / angle);
            }

            if (error > worst)
            {
                worst = error;
                index = i;
            }
        }

        if (index >= 0)
        {
            keep[index] = true;
            this.split(keep, from, index, angle, distance);
            this.split(keep, index, to, angle, distance);
        }
    }

    public int length()
    {
        return this.anchor.length;
    }
}
