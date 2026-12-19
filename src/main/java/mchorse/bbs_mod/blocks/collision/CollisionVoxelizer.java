package mchorse.bbs_mod.blocks.collision;

import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Turns triangles and solid boxes, given in block units, into a sparse voxel grid. The grid gets
 * coarser until the compressed result fits into a block entity's packet.
 */
public class CollisionVoxelizer
{
    private static final float[] UNITS = {0.125F, 0.25F, 0.5F, 1F};

    /* A client refuses NBT over 2 MB, the rest of the block's data has to fit as well */
    private static final int MAX_BYTES = 1_500_000;

    private static final int MAX_INDEX = 1_000_000;

    private static final float SPLIT_LENGTH = 4F;

    /* Surfaces lying exactly on a voxel boundary belong to the voxel below, so floors stay flush */
    private static final float BIAS = 0.001F;

    private float[] triangles = new float[9 * 1024];
    private int length;
    private double area;
    private final List<Vector3f[]> solids = new ArrayList<>();
    private final Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
    private final Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);

    public void triangle(Vector3f a, Vector3f b, Vector3f c)
    {
        if (!a.isFinite() || !b.isFinite() || !c.isFinite())
        {
            return;
        }

        if (this.length + 9 > this.triangles.length)
        {
            this.triangles = Arrays.copyOf(this.triangles, this.triangles.length * 2);
        }

        for (Vector3f point : new Vector3f[] {a, b, c})
        {
            this.triangles[this.length++] = point.x;
            this.triangles[this.length++] = point.y;
            this.triangles[this.length++] = point.z;
        }

        this.area += new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a)).length() * 0.5F;
        this.min.min(a).min(b).min(c);
        this.max.max(a).max(b).max(c);
    }

    public void solid(Vector3f from, Vector3f to)
    {
        if (!from.isFinite() || !to.isFinite())
        {
            return;
        }

        Vector3f low = new Vector3f(from).min(to);
        Vector3f high = new Vector3f(from).max(to);

        this.solids.add(new Vector3f[] {low, high});
        this.min.min(low);
        this.max.max(high);
    }

    /**
     * @return the baked voxels, or null when there is no geometry or it is too large to bake
     */
    public Result bake()
    {
        if (this.length == 0 && this.solids.isEmpty())
        {
            return null;
        }

        for (float unit : UNITS)
        {
            CollisionSections sections = this.bake(unit);

            if (sections == null || sections.isEmpty())
            {
                continue;
            }

            byte[] data = sections.compress();

            if (data.length <= MAX_BYTES)
            {
                return new Result(unit, sections, data);
            }
        }

        return null;
    }

    private CollisionSections bake(float unit)
    {
        double lowest = Math.min(this.min.x, Math.min(this.min.y, this.min.z)) / unit;
        double highest = Math.max(this.max.x, Math.max(this.max.y, this.max.z)) / unit;

        /* Surfaces alone would overflow the section limit, don't waste time on this unit */
        if (lowest < -MAX_INDEX || highest > MAX_INDEX || this.area / (unit * unit) > CollisionSections.MAX_SECTIONS * 200D)
        {
            return null;
        }

        CollisionSections sections = new CollisionSections();
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        Vector3f c = new Vector3f();

        for (int i = 0; i < this.length; i += 9)
        {
            a.set(this.triangles[i], this.triangles[i + 1], this.triangles[i + 2]).div(unit);
            b.set(this.triangles[i + 3], this.triangles[i + 4], this.triangles[i + 5]).div(unit);
            c.set(this.triangles[i + 6], this.triangles[i + 7], this.triangles[i + 8]).div(unit);

            this.rasterize(sections, a, b, c, 0);

            if (sections.size() > CollisionSections.MAX_SECTIONS)
            {
                return null;
            }
        }

        for (Vector3f[] solid : this.solids)
        {
            if (!this.fill(sections, this.toGrid(solid[0], unit), this.toGrid(solid[1], unit)))
            {
                return null;
            }
        }

        return sections;
    }

    private Vector3f toGrid(Vector3f point, float unit)
    {
        return new Vector3f(point).div(unit);
    }

    private boolean fill(CollisionSections sections, Vector3f from, Vector3f to)
    {
        int x1 = (int) Math.floor(from.x + BIAS);
        int y1 = (int) Math.floor(from.y + BIAS);
        int z1 = (int) Math.floor(from.z + BIAS);
        int x2 = Math.max(x1 + 1, (int) Math.ceil(to.x - BIAS));
        int y2 = Math.max(y1 + 1, (int) Math.ceil(to.y - BIAS));
        int z2 = Math.max(z1 + 1, (int) Math.ceil(to.z - BIAS));

        if ((double) (x2 - x1) * (y2 - y1) * (z2 - z1) > CollisionSections.MAX_SECTIONS * 4096D)
        {
            return false;
        }

        for (int y = y1; y < y2; y++)
        {
            for (int z = z1; z < z2; z++)
            {
                for (int x = x1; x < x2; x++)
                {
                    sections.set(x, y, z);
                }
            }

            if (sections.size() > CollisionSections.MAX_SECTIONS)
            {
                return false;
            }
        }

        return true;
    }

    private void rasterize(CollisionSections sections, Vector3f a, Vector3f b, Vector3f c, int depth)
    {
        float ab = a.distanceSquared(b);
        float bc = b.distanceSquared(c);
        float ca = c.distanceSquared(a);
        float longest = Math.max(ab, Math.max(bc, ca));

        if (longest > SPLIT_LENGTH * SPLIT_LENGTH && depth < 32)
        {
            if (longest == ab)
            {
                Vector3f middle = new Vector3f(a).add(b).mul(0.5F);

                this.rasterize(sections, a, middle, c, depth + 1);
                this.rasterize(sections, middle, b, c, depth + 1);
            }
            else if (longest == bc)
            {
                Vector3f middle = new Vector3f(b).add(c).mul(0.5F);

                this.rasterize(sections, a, b, middle, depth + 1);
                this.rasterize(sections, a, middle, c, depth + 1);
            }
            else
            {
                Vector3f middle = new Vector3f(c).add(a).mul(0.5F);

                this.rasterize(sections, a, b, middle, depth + 1);
                this.rasterize(sections, middle, b, c, depth + 1);
            }

            return;
        }

        Vector3f low = new Vector3f(a).min(b).min(c).sub(BIAS, BIAS, BIAS);
        Vector3f high = new Vector3f(a).max(b).max(c).sub(BIAS, BIAS, BIAS);
        Vector3f center = new Vector3f();
        Vector3f p = new Vector3f();
        Vector3f q = new Vector3f();
        Vector3f r = new Vector3f();

        for (int x = (int) Math.floor(low.x); x <= (int) Math.floor(high.x); x++)
        {
            for (int y = (int) Math.floor(low.y); y <= (int) Math.floor(high.y); y++)
            {
                for (int z = (int) Math.floor(low.z); z <= (int) Math.floor(high.z); z++)
                {
                    if (sections.get(x, y, z))
                    {
                        continue;
                    }

                    center.set(x + 0.5F + BIAS, y + 0.5F + BIAS, z + 0.5F + BIAS);
                    a.sub(center, p);
                    b.sub(center, q);
                    c.sub(center, r);

                    if (this.overlaps(p, q, r))
                    {
                        sections.set(x, y, z);
                    }
                }
            }
        }
    }

    /* Separating axis test of a triangle against a unit cube centered on the origin. The cube's own
     * axes are already covered by iterating the triangle's bounds. */
    private boolean overlaps(Vector3f a, Vector3f b, Vector3f c)
    {
        Vector3f ab = new Vector3f(b).sub(a);
        Vector3f bc = new Vector3f(c).sub(b);
        Vector3f ca = new Vector3f(a).sub(c);
        Vector3f normal = new Vector3f(ab).cross(bc);

        if (this.separates(normal.x, normal.y, normal.z, a, b, c))
        {
            return false;
        }

        for (Vector3f edge : new Vector3f[] {ab, bc, ca})
        {
            if (this.separates(0F, -edge.z, edge.y, a, b, c) || this.separates(edge.z, 0F, -edge.x, a, b, c) || this.separates(-edge.y, edge.x, 0F, a, b, c))
            {
                return false;
            }
        }

        return true;
    }

    private boolean separates(float x, float y, float z, Vector3f a, Vector3f b, Vector3f c)
    {
        float pa = a.x * x + a.y * y + a.z * z;
        float pb = b.x * x + b.y * y + b.z * z;
        float pc = c.x * x + c.y * y + c.z * z;
        float radius = 0.5F * (Math.abs(x) + Math.abs(y) + Math.abs(z));

        return Math.min(pa, Math.min(pb, pc)) > radius || Math.max(pa, Math.max(pb, pc)) < -radius;
    }

    public static record Result(float unit, CollisionSections sections, byte[] data)
    {}
}
