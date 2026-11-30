package org.qualet.irl.light.shadow;

import org.joml.Matrix4f;

public interface OccluderBatch
{
    long mark();

    void terminateRun(Matrix4f view, Matrix4f proj);
}
