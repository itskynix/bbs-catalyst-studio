package mchorse.bbs_mod.client;

import mchorse.bbs_mod.blocks.collision.CollisionVoxelizer;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class RainShape extends CollisionVoxelizer
{
    private static final float CELL = 0.0625F;
    private static final int GROW = 2;
    private static final int MAX_SIDE = 1024;

    private final List<Vector3f[]> faces = new ArrayList<>();
    private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
    private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);

    private float cell;
    private int width;
    private int depth;
    private float[] top;
    private float[] bottom;
    private float[] roof;

    @Override
    public void triangle(Vector3f a, Vector3f b, Vector3f c)
    {
        if (!a.isFinite() || !b.isFinite() || !c.isFinite())
        {
            return;
        }

        this.faces.add(new Vector3f[] {new Vector3f(a), new Vector3f(b), new Vector3f(c)});
        this.min.min(a).min(b).min(c);
        this.max.max(a).max(b).max(c);
    }

    @Override
    public void solid(Vector3f from, Vector3f to)
    {
        for (float y : new float[] {from.y, to.y})
        {
            Vector3f a = new Vector3f(from.x, y, from.z);
            Vector3f b = new Vector3f(to.x, y, from.z);
            Vector3f c = new Vector3f(to.x, y, to.z);
            Vector3f d = new Vector3f(from.x, y, to.z);

            this.triangle(a, b, c);
            this.triangle(a, c, d);
        }
    }

    public boolean finish()
    {
        if (this.faces.isEmpty())
        {
            return false;
        }

        float side = Math.max(this.max.x - this.min.x, this.max.z - this.min.z);

        this.cell = Math.max(CELL, side / MAX_SIDE);
        this.min.sub(this.cell * GROW, 0F, this.cell * GROW);
        this.width = (int) ((this.max.x - this.min.x) / this.cell) + 1 + GROW;
        this.depth = (int) ((this.max.z - this.min.z) / this.cell) + 1 + GROW;

        float[] high = new float[this.width * this.depth];
        float[] low = new float[this.width * this.depth];

        Arrays.fill(high, Float.NEGATIVE_INFINITY);
        Arrays.fill(low, Float.POSITIVE_INFINITY);

        for (Vector3f[] face : this.faces)
        {
            this.stamp(face[0], face[1], face[2], high, low);
        }

        this.faces.clear();
        this.roof = high;
        this.grow(high, low);

        return true;
    }

    private void stamp(Vector3f a, Vector3f b, Vector3f c, float[] high, float[] low)
    {
        float edge = Math.max(flat(a, b), Math.max(flat(b, c), flat(c, a)));
        int steps = (int) Math.ceil(edge / (this.cell * 0.5F)) + 1;

        for (int i = 0; i <= steps; i++)
        {
            for (int j = 0; j <= steps - i; j++)
            {
                float u = i / (float) steps;
                float v = j / (float) steps;
                float w = 1F - u - v;
                float x = a.x * w + b.x * u + c.x * v;
                float y = a.y * w + b.y * u + c.y * v;
                float z = a.z * w + b.z * u + c.z * v;
                int index = this.index(x, z);

                if (index >= 0)
                {
                    high[index] = Math.max(high[index], y);
                    low[index] = Math.min(low[index], y);
                }
            }
        }
    }

    private void grow(float[] high, float[] low)
    {
        this.top = new float[high.length];
        this.bottom = new float[low.length];

        for (int z = 0; z < this.depth; z++)
        {
            for (int x = 0; x < this.width; x++)
            {
                float most = Float.NEGATIVE_INFINITY;
                float least = Float.POSITIVE_INFINITY;

                for (int j = Math.max(0, z - GROW); j <= Math.min(this.depth - 1, z + GROW); j++)
                {
                    for (int i = Math.max(0, x - GROW); i <= Math.min(this.width - 1, x + GROW); i++)
                    {
                        most = Math.max(most, high[i + j * this.width]);
                        least = Math.min(least, low[i + j * this.width]);
                    }
                }

                this.top[x + z * this.width] = most;
                this.bottom[x + z * this.width] = least;
            }
        }
    }

    private static float flat(Vector3f a, Vector3f b)
    {
        return (float) Math.hypot(a.x - b.x, a.z - b.z);
    }

    private int index(float x, float z)
    {
        int column = (int) Math.floor((x - this.min.x) / this.cell);
        int row = (int) Math.floor((z - this.min.z) / this.cell);

        return column < 0 || row < 0 || column >= this.width || row >= this.depth ? -1 : column + row * this.width;
    }

    public boolean covers(float x, float y, float z)
    {
        int index = this.index(x, z);

        return index >= 0 && y < this.top[index] && y > this.bottom[index];
    }

    public boolean roof(float across, float along, Vector3f out)
    {
        int column = Math.min((int) (across * this.width), this.width - 1);
        int row = Math.min((int) (along * this.depth), this.depth - 1);
        float height = this.roof[column + row * this.width];

        out.set(this.min.x + across * this.width * this.cell, height, this.min.z + along * this.depth * this.cell);

        return height != Float.NEGATIVE_INFINITY;
    }

    public Vector3f getMin()
    {
        return this.min;
    }

    public Vector3f getMax()
    {
        return this.max;
    }

    public float getRadius()
    {
        float x = Math.max(Math.abs(this.min.x), Math.abs(this.max.x));
        float y = Math.max(Math.abs(this.min.y), Math.abs(this.max.y));
        float z = Math.max(Math.abs(this.min.z), Math.abs(this.max.z));

        return (float) Math.sqrt(x * x + y * y + z * z);
    }
}
