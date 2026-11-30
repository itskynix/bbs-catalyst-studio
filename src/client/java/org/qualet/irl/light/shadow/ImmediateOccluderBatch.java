package org.qualet.irl.light.shadow;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import org.joml.Matrix4f;

final class ImmediateOccluderBatch implements OccluderBatch
{
    private VertexConsumerProvider.Immediate immediate;
    private MatrixStack matrices;

    void bind(VertexConsumerProvider.Immediate immediate, MatrixStack matrices)
    {
        this.immediate = immediate;
        this.matrices = matrices;
    }

    VertexConsumerProvider.Immediate immediate()
    {
        return immediate;
    }

    MatrixStack matrices()
    {
        return matrices;
    }

    @Override
    public long mark()
    {
        return 0L;
    }

    @Override
    public void terminateRun(Matrix4f view, Matrix4f proj)
    {
        ShadowRenderer.flushCasterImmediate(immediate, view, proj);
    }
}
