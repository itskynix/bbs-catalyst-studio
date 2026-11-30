package org.qualet.irl.light;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.IntSupplier;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;

import org.qualet.irl.light.shadow.PointDepthAtlas;
import org.qualet.irl.light.shadow.PointShadowEvsm;
import org.qualet.irl.light.shadow.PointShadowPyramid;
import org.qualet.irl.light.shadow.SpotShadowEvsm;
import org.qualet.irl.light.shadow.SpotShadowPyramid;
import org.qualet.irl.light.shadow.SpotlightDepthAtlas;

public final class IrlSamplers
{
    @FunctionalInterface
    public interface SamplerConsumer
    {
        void accept(String name, IntSupplier glId, int glTarget);
    }

    private static final class Entry
    {
        final IntSupplier glId;
        final int glTarget;

        Entry(IntSupplier glId, int glTarget)
        {
            this.glId = glId;
            this.glTarget = glTarget;
        }
    }

    private static final Map<String, Entry> SAMPLERS = new LinkedHashMap<>();
    private static Entry[] arraySamplers = new Entry[0];

    static
    {
        register("irl_spotShadowAtlas", SpotlightDepthAtlas::getGlTextureId, GL11.GL_TEXTURE_2D);
        register("irl_pointShadowAtlas", PointDepthAtlas::getGlTextureId, GL11.GL_TEXTURE_2D);
        register("irl_spotShadowPyramid", SpotShadowPyramid::getGlTextureId, GL11.GL_TEXTURE_2D);
        register("irl_pointShadowPyramid", () -> PointShadowPyramid.getGlTextureId(0), GL30.GL_TEXTURE_2D_ARRAY);
        register("irl_spotEvsm", SpotShadowEvsm::getGlTextureId, GL11.GL_TEXTURE_2D);
        register("irl_pointEvsm", () -> PointShadowEvsm.getGlTextureId(0), GL40.GL_TEXTURE_CUBE_MAP_ARRAY);
        register("irl_pointShadowPyramid1", () -> PointShadowPyramid.getGlTextureId(1), GL30.GL_TEXTURE_2D_ARRAY);
        register("irl_pointEvsm1", () -> PointShadowEvsm.getGlTextureId(1), GL40.GL_TEXTURE_CUBE_MAP_ARRAY);
        register("irl_pointShadowPyramid2", () -> PointShadowPyramid.getGlTextureId(2), GL30.GL_TEXTURE_2D_ARRAY);
        register("irl_pointEvsm2", () -> PointShadowEvsm.getGlTextureId(2), GL40.GL_TEXTURE_CUBE_MAP_ARRAY);
        register("irl_blueNoise", BlueNoiseTexture::getId, GL11.GL_TEXTURE_2D);
    }

    private IrlSamplers()
    {
    }

    public static void register(String name, IntSupplier glId, int glTarget)
    {
        SAMPLERS.put(name, new Entry(glId, glTarget));
        arraySamplers = SAMPLERS.values().stream()
            .filter(entry -> entry.glTarget != GL11.GL_TEXTURE_2D)
            .toArray(Entry[]::new);
    }

    public static void forEach(SamplerConsumer consumer)
    {
        for (Map.Entry<String, Entry> e : SAMPLERS.entrySet())
        {
            Entry entry = e.getValue();
            consumer.accept(e.getKey(), entry.glId, entry.glTarget);
        }
    }

    public static int glTargetFor(String name)
    {
        Entry entry = SAMPLERS.get(name);
        return entry != null ? entry.glTarget : GL11.GL_TEXTURE_2D;
    }

    public static int glTargetForTexture(int textureId)
    {
        if (textureId != 0)
        {
            for (Entry entry : arraySamplers)
            {
                if (entry.glId.getAsInt() == textureId)
                {
                    return entry.glTarget;
                }
            }
        }
        return GL11.GL_TEXTURE_2D;
    }
}
