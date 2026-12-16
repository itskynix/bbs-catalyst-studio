package mchorse.bbs_mod.videodance;

import org.joml.Vector3f;

import java.util.Locale;

public class DanceScript
{
    private static final double ANGLE = 1.5D;
    private static final float MOVE = 0.01F;

    public static void write(StringBuilder out, DanceMotion motion, boolean simplify)
    {
        boolean[] keep = motion.keyframes(simplify ? 9D : 0D, 0.05D);
        double[][] last = new double[DanceMotion.BONES.length][4];
        boolean[] written = new boolean[DanceMotion.BONES.length];

        for (int i = 0; i < motion.length(); i++)
        {
            if (!keep[i])
            {
                continue;
            }

            StringBuilder block = new StringBuilder();

            for (int bone = 0; bone < DanceMotion.BONES.length; bone++)
            {
                Vector3f rotation = motion.rotations[i][bone];
                double[] turn = {Math.toDegrees(rotation.x), Math.toDegrees(rotation.y), Math.toDegrees(rotation.z)};

                if (motion.manual[i] || !written[bone] || Math.max(Math.abs(turn[0] - last[bone][0]), Math.max(Math.abs(turn[1] - last[bone][1]), Math.abs(turn[2] - last[bone][2]))) >= ANGLE)
                {
                    written[bone] = true;
                    last[bone][0] = turn[0];
                    last[bone][1] = turn[1];
                    last[bone][2] = turn[2];
                    block.append("animate(\"").append(DanceMotion.BONES[bone]).append("\", ").append(format(turn[0])).append(", ").append(format(turn[1])).append(", ").append(format(turn[2])).append(")\n");
                }
            }

            Vector3f move = motion.anchor[i];

            if (motion.manual[i] || i == 0 || move.distance((float) last[0][3], (float) last[1][3], (float) last[2][3]) >= MOVE)
            {
                last[0][3] = move.x;
                last[1][3] = move.y;
                last[2][3] = move.z;
                block.append("animatePos(\"").append(DanceMotion.BONES[0]).append("\", ").append(format(move.x)).append(", ").append(format(move.y)).append(", ").append(format(move.z)).append(")\n");
            }

            if (block.length() > 0)
            {
                out.append("@tick ").append(i).append(" linear\n").append(block);
            }
        }
    }

    private static String format(double value)
    {
        String text = String.format(Locale.ROOT, "%.1f", value);

        return text.equals("-0.0") ? "0.0" : text;
    }
}
