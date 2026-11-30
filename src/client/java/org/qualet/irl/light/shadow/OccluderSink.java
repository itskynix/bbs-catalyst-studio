package org.qualet.irl.light.shadow;

import net.minecraft.util.math.Box;

public interface OccluderSink
{
    void emitFromBox(Object caster, int type, boolean isStatic,
                     double interpX, double interpY, double interpZ,
                     Box box, float scale, long staticHash);

    void emit(Object caster, int type, boolean isStatic,
              float cx, float cy, float cz, float radius, long staticHash);
}
