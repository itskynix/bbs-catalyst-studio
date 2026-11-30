package mchorse.bbs_mod.physics.cloth;

public class ClothState
{
    private final int columns;
    private final int rows;

    private final float[] previous;
    private final float[] current;

    private boolean known;

    public ClothState(int columns, int rows)
    {
        this.columns = columns;
        this.rows = rows;
        this.previous = new float[columns * rows * 3];
        this.current = new float[columns * rows * 3];
    }

    public int getColumns()
    {
        return this.columns;
    }

    public int getRows()
    {
        return this.rows;
    }

    public boolean isKnown()
    {
        return this.known;
    }

    public void set(float[] values, boolean teleport)
    {
        boolean had = this.known;

        System.arraycopy(this.current, 0, this.previous, 0, this.current.length);
        System.arraycopy(values, 0, this.current, 0, this.current.length);

        if (teleport || !had)
        {
            System.arraycopy(this.current, 0, this.previous, 0, this.current.length);
        }

        this.known = true;
    }

    public void setUnsimulated()
    {
        this.known = false;
    }

    public float get(int vertex, int axis, float transition)
    {
        int at = vertex * 3 + axis;

        return this.previous[at] + (this.current[at] - this.previous[at]) * transition;
    }
}
