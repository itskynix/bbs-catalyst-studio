package mchorse.bbs_mod.forms.effects;

import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.pose.Transform;

public class ShakeEffect extends FormEffect
{
    public static final String TYPE = "shake";

    private static final float[][] RATES = {{1F, 2.31F, 3.77F}, {1.37F, 2.93F, 4.19F}, {1.71F, 2.47F, 3.53F}};
    private static final float[][] PHASES = {{0F, 1.7F, 4.1F}, {2.3F, 0.4F, 5.2F}, {3.1F, 5.9F, 1.1F}};

    public final ValueFloat speed = new ValueFloat("speed", 8F, 0.1F, 60F);
    public final ValueFloat movement = new ValueFloat("movement", 0.04F, 0F, 4F);
    public final ValueFloat turning = new ValueFloat("turning", 2F, 0F, 90F);
    public final ValueInt seed = new ValueInt("seed", 0, 0, 9999);

    public ShakeEffect(String id)
    {
        super(id);

        this.add(this.speed);
        this.add(this.movement);
        this.add(this.turning);
        this.add(this.seed);
    }

    @Override
    public String getType()
    {
        return TYPE;
    }

    public void apply(Transform transform, float seconds, float strength)
    {
        float time = seconds * this.speed.get() + this.seed.get() * 17.31F;
        float move = this.movement.get() * strength;
        float turn = (float) Math.toRadians(this.turning.get()) * strength;

        transform.translate.add(this.noise(0, time) * move, this.noise(1, time) * move, this.noise(2, time) * move);
        transform.rotate.add(this.noise(0, time + 11.7F) * turn, this.noise(1, time + 11.7F) * turn, this.noise(2, time + 11.7F) * turn);
    }

    private float noise(int axis, float time)
    {
        float sum = 0F;

        for (int i = 0; i < 3; i++)
        {
            sum += (float) Math.sin(time * RATES[axis][i] + PHASES[axis][i]);
        }

        return sum / 3F;
    }
}
