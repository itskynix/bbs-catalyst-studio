package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.cubic.weld.WeldBinding;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class WeldPatchBuffer
{
    private static final float EPS_SQ = 1.0e-12F;

    private final int capacity;
    private final List<Patch> patches = new ArrayList<>();
    private int patchCount;

    private final List<SeamEdge> seamEdges = new ArrayList<>();
    private int seamEdgeCount;

    private final Vector3f[] sharedA;
    private final Vector3f[] sharedB;
    private final Vector3f sample = new Vector3f();

    public WeldPatchBuffer(int subdivisions)
    {
        this.capacity = (subdivisions + 1) * (subdivisions + 1);
        this.sharedA = vectors(subdivisions + 1);
        this.sharedB = vectors(subdivisions + 1);
    }

    public Patch add(ModelGroup group, int nS, int nT)
    {
        if (this.patchCount == this.patches.size())
        {
            this.patches.add(new Patch(this.capacity));
        }

        Patch patch = this.patches.get(this.patchCount++);

        patch.group = group;
        patch.nS = nS;
        patch.nT = nT;

        return patch;
    }

    public void addSeamEdge(Patch patch, WeldBinding.Layer layer, boolean source, Edge edge, int seamA, int seamB)
    {
        if (this.seamEdgeCount == this.seamEdges.size())
        {
            this.seamEdges.add(new SeamEdge());
        }

        SeamEdge seamEdge = this.seamEdges.get(this.seamEdgeCount++);

        seamEdge.patch = patch;
        seamEdge.layer = layer;
        seamEdge.source = source;
        seamEdge.edge = edge;
        seamEdge.seamA = seamA;
        seamEdge.seamB = seamB;
    }

    public int size()
    {
        return this.patchCount;
    }

    public Patch get(int index)
    {
        return this.patches.get(index);
    }

    public void clear()
    {
        this.patchCount = 0;
        this.seamEdgeCount = 0;
    }

    public void resolveSeams()
    {
        for (int i = 0; i < this.seamEdgeCount; i++)
        {
            SeamEdge target = this.seamEdges.get(i);

            if (target.source || !target.layer.smooth)
            {
                continue;
            }

            for (int j = 0; j < this.seamEdgeCount; j++)
            {
                SeamEdge source = this.seamEdges.get(j);

                if (source.source && source.layer == target.layer && target.sameSeam(source))
                {
                    this.shareNormals(target, source);
                }
            }
        }
    }

    private void shareNormals(SeamEdge a, SeamEdge b)
    {
        boolean reversed = a.seamA != b.seamA;
        int segmentsA = a.segments();
        int segmentsB = b.segments();

        for (int i = 0; i <= segmentsA; i++)
        {
            float p = (float) i / segmentsA;

            this.average(a.normal(i), this.sampleNormal(b, reversed ? 1F - p : p), this.sharedA[i]);
        }

        for (int j = 0; j <= segmentsB; j++)
        {
            float p = (float) j / segmentsB;

            this.average(b.normal(j), this.sampleNormal(a, reversed ? 1F - p : p), this.sharedB[j]);
        }

        for (int i = 0; i <= segmentsA; i++)
        {
            a.normal(i).set(this.sharedA[i]);
        }

        for (int j = 0; j <= segmentsB; j++)
        {
            b.normal(j).set(this.sharedB[j]);
        }
    }

    private Vector3f sampleNormal(SeamEdge edge, float p)
    {
        int segments = edge.segments();
        float x = p * segments;
        int j0 = Math.max(0, Math.min(segments, (int) Math.floor(x)));
        int j1 = Math.min(segments, j0 + 1);

        return this.sample.set(edge.normal(j0)).lerp(edge.normal(j1), x - j0).normalize();
    }

    private void average(Vector3f own, Vector3f other, Vector3f dest)
    {
        dest.set(own).add(other);

        if (dest.lengthSquared() < EPS_SQ)
        {
            dest.set(own);
        }
        else
        {
            dest.normalize();
        }
    }

    public enum Edge
    {
        ROW_0, ROW_N, COL_0, COL_N
    }

    public static class Patch
    {
        public ModelGroup group;
        public int nS;
        public int nT;

        public final Vector3f[] pos;
        public final Vector3f[] normal;
        public final float[] u;
        public final float[] v;

        private Patch(int capacity)
        {
            this.pos = vectors(capacity);
            this.normal = vectors(capacity);
            this.u = new float[capacity];
            this.v = new float[capacity];
        }

        public int index(int col, int row)
        {
            return row * (this.nS + 1) + col;
        }

        public int edgePoint(Edge edge, int i)
        {
            switch (edge)
            {
                case ROW_0: return this.index(i, 0);
                case ROW_N: return this.index(i, this.nT);
                case COL_0: return this.index(0, i);
                default: return this.index(this.nS, i);
            }
        }

        public int edgeSegments(Edge edge)
        {
            return edge == Edge.ROW_0 || edge == Edge.ROW_N ? this.nS : this.nT;
        }
    }

    private static class SeamEdge
    {
        private Patch patch;
        private WeldBinding.Layer layer;
        private boolean source;
        private Edge edge;
        private int seamA;
        private int seamB;

        private boolean sameSeam(SeamEdge other)
        {
            return (this.seamA == other.seamA && this.seamB == other.seamB) || (this.seamA == other.seamB && this.seamB == other.seamA);
        }

        private int segments()
        {
            return this.patch.edgeSegments(this.edge);
        }

        private Vector3f normal(int i)
        {
            return this.patch.normal[this.patch.edgePoint(this.edge, i)];
        }
    }

    private static Vector3f[] vectors(int count)
    {
        Vector3f[] vectors = new Vector3f[count];

        for (int i = 0; i < count; i++)
        {
            vectors[i] = new Vector3f();
        }

        return vectors;
    }
}
