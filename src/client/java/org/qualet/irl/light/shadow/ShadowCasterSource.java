package org.qualet.irl.light.shadow;

import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;

public interface ShadowCasterSource
{
    void collect(ClientWorld world, Vec3d camPos, float tickDelta, OccluderSink sink);

    default CasterRevision revision(Object caster, int type, float tickDelta)
    {
        return CasterRevision.UNKNOWN;
    }

    void emitOccluder(Object caster, int type, float tickDelta, OccluderBatch batch);
}
