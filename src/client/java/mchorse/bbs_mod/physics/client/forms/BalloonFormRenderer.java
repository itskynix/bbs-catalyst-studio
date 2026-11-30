package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.balloon.BalloonState;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Vector3f;

public class BalloonFormRenderer extends TexturedMeshFormRenderer<BalloonForm>
{
    private final Vector3f centroid = new Vector3f();

    public BalloonFormRenderer(BalloonForm form)
    {
        super(form);
    }

    @Override
    protected void applyPreviewTransform(MatrixStack stack)
    {
        float scale = 0.9F / Math.max(this.form.radius.get(), 0.1F);

        stack.scale(scale, scale, scale);
    }

    @Override
    protected int getVertexCount()
    {
        return this.form.getVertexCount();
    }

    @Override
    protected void fillPositions(float transition)
    {
        int count = this.form.getVertexCount();
        BalloonState state = this.form.state;
        boolean simulated = state != null && state.isKnown() && state.getCount() == count;
        Vector3f point = new Vector3f();

        for (int i = 0; i < count; i++)
        {
            if (simulated)
            {
                this.positions[i * 3] = state.get(i, 0, transition);
                this.positions[i * 3 + 1] = state.get(i, 1, transition);
                this.positions[i * 3 + 2] = state.get(i, 2, transition);
            }
            else
            {
                this.form.spherePoint(i, point);

                this.positions[i * 3] = point.x;
                this.positions[i * 3 + 1] = point.y;
                this.positions[i * 3 + 2] = point.z;
            }
        }

        this.centroid.set(0F, 0F, 0F);

        for (int i = 0; i < count; i++)
        {
            this.centroid.add(this.positions[i * 3], this.positions[i * 3 + 1], this.positions[i * 3 + 2]);
        }

        this.centroid.div(count);
    }

    @Override
    protected void normalAt(int i, float side, Vector3f out)
    {
        out.set(
            this.positions[i * 3] - this.centroid.x,
            this.positions[i * 3 + 1] - this.centroid.y,
            this.positions[i * 3 + 2] - this.centroid.z);

        if (out.lengthSquared() < 1e-16F)
        {
            out.set(0F, 1F, 0F);
        }
        else
        {
            out.normalize();
        }

        out.mul(side);
    }

    @Override
    protected void emit(MeshTarget target)
    {
        for (int pass = 0; pass < 2; pass++)
        {
            this.emitSide(target, pass == 0 ? 1F : -1F);
        }
    }

    private void emitSide(MeshTarget target, float side)
    {
        int segments = this.form.segments.get();

        int rings = this.form.getRings();
        int south = this.form.getSouthPole();

        for (int s = 0; s < segments; s++)
        {
            float su1 = s / (float) segments;
            float su2 = (s + 1) / (float) segments;

            int a = 1 + s;
            int b = 1 + (s + 1) % segments;

            this.triangle(target, side,
                0, (su1 + su2) / 2F, 0F, b, su2, ringV(0, rings), a, su1, ringV(0, rings));

            int bottomA = 1 + (rings - 1) * segments + s;
            int bottomB = 1 + (rings - 1) * segments + (s + 1) % segments;

            this.triangle(target, side,
                south, (su1 + su2) / 2F, 1F, bottomA, su1, ringV(rings - 1, rings), bottomB, su2, ringV(rings - 1, rings));
        }

        for (int r = 0; r < rings - 1; r++)
        {
            float rv1 = ringV(r, rings);
            float rv2 = ringV(r + 1, rings);

            for (int s = 0; s < segments; s++)
            {
                float su1 = s / (float) segments;
                float su2 = (s + 1) / (float) segments;

                int tl = 1 + r * segments + s;
                int tr = 1 + r * segments + (s + 1) % segments;

                this.triangle(target, side, tl, su1, rv1, tr + segments, su2, rv2, tl + segments, su1, rv2);
                this.triangle(target, side, tl, su1, rv1, tr, su2, rv1, tr + segments, su2, rv2);
            }
        }
    }

    private static float ringV(int r, int rings)
    {
        return (r + 1) / (float) (rings + 1);
    }

    private void triangle(MeshTarget target, float side,
        int i0, float u0, float v0, int i1, float u1, float v1, int i2, float u2, float v2)
    {
        if (side > 0F)
        {
            this.vertex(target, i0, u0, v0, side);
            this.vertex(target, i1, u1, v1, side);
            this.vertex(target, i2, u2, v2, side);
        }
        else
        {
            this.vertex(target, i2, u2, v2, side);
            this.vertex(target, i1, u1, v1, side);
            this.vertex(target, i0, u0, v0, side);
        }
    }
}
