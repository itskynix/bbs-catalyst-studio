package mchorse.bbs_mod.forms;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.fantastic.ParticleRenderingPhase;
import net.irisshaders.iris.fantastic.PhasedParticleEngine;
import net.irisshaders.iris.pipeline.WorldRenderingPhase;
import net.irisshaders.iris.pipeline.WorldRenderingPipeline;
import net.minecraft.client.MinecraftClient;

import java.lang.reflect.Field;

final class IrisPortalPhases
{
    private static Field particlePhaseField;
    private static boolean particlePhaseSearched;
    private static boolean failed;

    private IrisPortalPhases()
    {}

    private static WorldRenderingPipeline pipeline()
    {
        return Iris.getPipelineManager().getPipelineNullable();
    }

    static Object beginEntities()
    {
        if (failed)
        {
            return null;
        }

        try
        {
            WorldRenderingPipeline pipeline = pipeline();

            if (pipeline == null)
            {
                return null;
            }

            WorldRenderingPhase previous = pipeline.getPhase();

            pipeline.setPhase(WorldRenderingPhase.ENTITIES);

            return previous;
        }
        catch (Throwable e)
        {
            fail(e);

            return null;
        }
    }

    static void endPhase(Object previous)
    {
        if (!(previous instanceof WorldRenderingPhase phase))
        {
            return;
        }

        try
        {
            WorldRenderingPipeline pipeline = pipeline();

            if (pipeline != null)
            {
                pipeline.setPhase(phase);
            }
        }
        catch (Throwable e)
        {
            fail(e);
        }
    }

    static Object beginParticles()
    {
        if (failed)
        {
            return null;
        }

        try
        {
            Object engine = MinecraftClient.getInstance().particleManager;

            if (!(engine instanceof PhasedParticleEngine phased))
            {
                return null;
            }

            Object previous = particlePhase(engine);

            phased.setParticleRenderingPhase(ParticleRenderingPhase.EVERYTHING);

            return previous == null ? ParticleRenderingPhase.TRANSLUCENT : previous;
        }
        catch (Throwable e)
        {
            fail(e);

            return null;
        }
    }

    static void endParticles(Object previous)
    {
        if (!(previous instanceof ParticleRenderingPhase phase))
        {
            return;
        }

        try
        {
            if (MinecraftClient.getInstance().particleManager instanceof PhasedParticleEngine phased)
            {
                phased.setParticleRenderingPhase(phase);
            }
        }
        catch (Throwable e)
        {
            fail(e);
        }
    }

    static Object currentPhase()
    {
        if (failed)
        {
            return null;
        }

        try
        {
            WorldRenderingPipeline pipeline = pipeline();

            return pipeline == null ? null : pipeline.getPhase();
        }
        catch (Throwable e)
        {
            fail(e);

            return null;
        }
    }

    private static Object particlePhase(Object engine)
    {
        try
        {
            if (!particlePhaseSearched)
            {
                particlePhaseSearched = true;

                for (Class<?> c = engine.getClass(); c != null && particlePhaseField == null; c = c.getSuperclass())
                {
                    for (Field field : c.getDeclaredFields())
                    {
                        if (field.getType() == ParticleRenderingPhase.class && !java.lang.reflect.Modifier.isStatic(field.getModifiers()))
                        {
                            field.setAccessible(true);
                            particlePhaseField = field;

                            break;
                        }
                    }
                }
            }

            return particlePhaseField == null ? null : particlePhaseField.get(engine);
        }
        catch (Throwable e)
        {
            return null;
        }
    }

    private static void fail(Throwable e)
    {
        failed = true;

        System.err.println("[BBS] Keeping Iris's rendering phase through a portal failed, and is left alone from now on: " + e);
    }
}
