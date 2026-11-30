package mchorse.bbs_mod.forms.forms;

import mchorse.bbs_mod.settings.values.base.BaseKeyframeFactoryValue;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;


public class ValueLattice extends ValueGroup
{
    public static final int SIDE = 3;
    public static final int SLOTS = SIDE * SIDE * SIDE;

    public final ValueBoolean enabled = new ValueBoolean("enabled", false);
    public final ValueInt dimensions = new ValueInt("dimensions", 2, 2, 3);
    public final ValueString targetBone = new ValueString("target_bone", "");
    public final ValueFloat shiftX = new ValueFloat("shift_x", 0F, -64F, 64F);
    public final ValueFloat shiftY = new ValueFloat("shift_y", 0F, -64F, 64F);
    public final ValueFloat shiftZ = new ValueFloat("shift_z", 0F, -64F, 64F);
    public final ValueBoolean bulgeEnabled = new ValueBoolean("bulge_enabled", false);
    public final Points points;
    public final Bulge bulge;
    public final Center center;

    public ValueLattice(String id, Points points, Bulge bulge)
    {
        this(id, points, bulge, new Center("lattice_center"));
    }

    public ValueLattice(String id, Points points, Bulge bulge, Center center)
    {
        super(id);

        this.points = points;
        this.bulge = bulge;
        this.center = center;

        this.add(this.enabled);
        this.add(this.dimensions);
        this.add(this.targetBone);
        this.add(this.shiftX);
        this.add(this.shiftY);
        this.add(this.shiftZ);
        this.add(this.bulgeEnabled);
    }

    public org.joml.Vector3f shift()
    {
        float[] keyed = this.center.get();
        org.joml.Vector3f shift = new org.joml.Vector3f(this.shiftX.get(), this.shiftY.get(), this.shiftZ.get());

        if (keyed != null && keyed.length >= 3)
        {
            shift.add(keyed[0], keyed[1], keyed[2]);
        }

        return shift;
    }

    public boolean bulgeActive()
    {
        float[] sphere = this.bulge.get();

        return this.bulgeEnabled.get() && sphere.length >= 5 && sphere[3] > 0F && sphere[4] != 0F;
    }

    public boolean isDeforming()
    {
        return this.enabled.get() && !this.points.isZero() || this.bulgeActive();
    }

    public static final int PRESET_SQUASH = 0;
    public static final int PRESET_STRETCH = 1;
    public static final int PRESET_TWIST = 2;

    public void applyPreset(int preset, org.joml.Vector3f min, org.joml.Vector3f max)
    {
        float[] all = new float[SLOTS * 3];
        float width = max.x - min.x;
        float height = max.y - min.y;
        float length = max.z - min.z;
        float cx = (min.x + max.x) / 2F;
        float cz = (min.z + max.z) / 2F;
        int d = this.dimensions();

        for (int n = 0; n < this.count(); n++)
        {
            int[] cell = this.cell(n);
            float fx = cell[0] / (d - 1F);
            float fy = cell[1] / (d - 1F);
            float fz = cell[2] / (d - 1F);
            float side = fx * 2F - 1F;
            float depth = fz * 2F - 1F;
            float dx = 0F;
            float dy = 0F;
            float dz = 0F;

            switch (preset)
            {
                case PRESET_SQUASH ->
                {
                    dy = -0.25F * height * fy;
                    dx = 0.15F * width * side * 0.5F;
                    dz = 0.15F * length * depth * 0.5F;
                }
                case PRESET_STRETCH ->
                {
                    dy = 0.25F * height * fy;
                    dx = -0.12F * width * side * 0.5F;
                    dz = -0.12F * length * depth * 0.5F;
                }
                default ->
                {
                    float angle = (float) Math.toRadians(45D) * fy;
                    float px = min.x + width * fx - cx;
                    float pz = min.z + length * fz - cz;
                    float cos = (float) Math.cos(angle);
                    float sin = (float) Math.sin(angle);

                    dx = px * cos - pz * sin - px;
                    dz = px * sin + pz * cos - pz + 0.12F * length * fy * fy;
                }
            }

            int slot = this.slot(n) * 3;

            all[slot] = dx;
            all[slot + 1] = dy;
            all[slot + 2] = dz;
        }

        this.points.set(all);
    }

    public int dimensions()
    {
        return this.dimensions.get() >= SIDE ? SIDE : 2;
    }

    public boolean isActive()
    {
        return this.enabled.get() && !this.points.isZero();
    }

    public int count()
    {
        int d = this.dimensions();

        return d * d * d;
    }

    public int slot(int n)
    {
        int d = this.dimensions();
        int step = d == 2 ? 2 : 1;
        int i = n / (d * d);
        int j = n / d % d;
        int k = n % d;

        return ((i * step) * SIDE + (j * step)) * SIDE + k * step;
    }

    public int[] cell(int n)
    {
        int d = this.dimensions();

        return new int[] {n / (d * d), n / d % d, n % d};
    }

    public float[] get(int n)
    {
        float[] all = this.points.get();
        int slot = this.slot(n) * 3;

        return new float[] {all[slot], all[slot + 1], all[slot + 2]};
    }

    public void set(int n, float x, float y, float z)
    {
        float[] all = this.points.get().clone();
        int slot = this.slot(n) * 3;

        all[slot] = x;
        all[slot + 1] = y;
        all[slot + 2] = z;
        this.points.set(all);
    }

    public void clear()
    {
        this.points.set(new float[SLOTS * 3]);
    }

    public void setDimensions(int dimensions)
    {
        int next = dimensions >= SIDE ? SIDE : 2;

        if (next == this.dimensions())
        {
            return;
        }

        if (next == SIDE)
        {
            float[] all = this.points.get().clone();

            for (int i = 0; i < SIDE; i++)
            {
                for (int j = 0; j < SIDE; j++)
                {
                    for (int k = 0; k < SIDE; k++)
                    {
                        if (i % 2 == 0 && j % 2 == 0 && k % 2 == 0)
                        {
                            continue;
                        }

                        float u = i / 2F;
                        float v = j / 2F;
                        float w = k / 2F;
                        int at = ((i * SIDE) + j) * SIDE + k;

                        for (int axis = 0; axis < 3; axis++)
                        {
                            float sum = 0F;

                            for (int a = 0; a < 2; a++)
                            {
                                for (int b = 0; b < 2; b++)
                                {
                                    for (int c = 0; c < 2; c++)
                                    {
                                        float weight = (a == 0 ? 1F - u : u) * (b == 0 ? 1F - v : v) * (c == 0 ? 1F - w : w);

                                        sum += weight * all[(((a * 2) * SIDE) + (b * 2)) * SIDE * 3 + (c * 2) * 3 + axis];
                                    }
                                }
                            }

                            all[at * 3 + axis] = sum;
                        }
                    }
                }
            }

            this.points.set(all);
        }

        this.dimensions.set(next);
    }

    public static class Points extends BaseKeyframeFactoryValue<float[]>
    {
        public Points(String id)
        {
            super(id, KeyframeFactories.LATTICE, new float[SLOTS * 3]);
        }

        public boolean isZero()
        {
            for (float value : this.get())
            {
                if (value != 0F)
                {
                    return false;
                }
            }

            return true;
        }
    }

    public static class Bulge extends BaseKeyframeFactoryValue<float[]>
    {
        public Bulge(String id)
        {
            super(id, KeyframeFactories.BULGE, KeyframeFactories.BULGE.createEmpty());
        }
    }

    public static class Center extends BaseKeyframeFactoryValue<float[]>
    {
        public Center(String id)
        {
            super(id, KeyframeFactories.CENTER, KeyframeFactories.CENTER.createEmpty());
        }
    }
}
