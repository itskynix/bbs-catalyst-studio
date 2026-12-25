package mchorse.bbs_mod.client;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.camera.WorldFreeCam;
import mchorse.bbs_mod.mixin.client.ParticleAccessor;
import mchorse.bbs_mod.mixin.client.ParticleManagerAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ThreadLocalRandom;

public final class FilmRain
{
    private static final String PACKAGE = "pigcart.particlerain.";
    private static final double CUT_DISTANCE = 12D;
    private static final int LOADED_RADIUS = 32;
    private static final int FILL_PASSES = 15;
    private static final int FILL_AGE = 10;

    private static boolean searched;
    private static Method update;

    private static boolean searchedCulling;
    private static Field cullingInstance;
    private static Field culling;
    private static Object pausedConfig;

    private static ClientWorld world;
    private static Vec3d last;
    private static boolean pending;
    private static boolean filling;

    public static boolean isActive()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return mc.gameRenderer.getCamera().isReady()
            && (BBSModClient.getCameraController().getCurrent() != null || WorldFreeCam.isActive());
    }

    public static Vec3d center()
    {
        return MinecraftClient.getInstance().gameRenderer.getCamera().getPos();
    }

    public static BlockPos.Mutable place(BlockPos.Mutable pos, Entity entity, double x, double y, double z)
    {
        if (!isActive())
        {
            return pos.set(x, y, z);
        }

        Vec3d center = center();
        double scale = filling ? Math.cbrt(ThreadLocalRandom.current().nextDouble()) : 1D;

        return pos.set(
            center.x + (x - entity.getX()) * scale,
            center.y + (y - entity.getY()) * scale,
            center.z + (z - entity.getZ()) * scale
        );
    }

    public static void frame(Camera camera)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (camera != mc.gameRenderer.getCamera())
        {
            return;
        }

        RainShelters.nextFrame();

        if (mc.world != world)
        {
            world = mc.world;
            last = null;
        }

        if (mc.world == null || !isActive() || findUpdate() == null)
        {
            last = null;
            pending = false;

            return;
        }

        Vec3d position = camera.getPos();

        if (last == null || last.squaredDistanceTo(position) > CUT_DISTANCE * CUT_DISTANCE)
        {
            pending = true;
        }

        last = position;

        if (pending && isLoaded(mc.world, BlockPos.ofFloored(position)))
        {
            pending = false;

            fill(mc);
        }
    }

    private static boolean isLoaded(ClientWorld world, BlockPos pos)
    {
        for (int x = -LOADED_RADIUS; x <= LOADED_RADIUS; x += 16)
        {
            for (int z = -LOADED_RADIUS; z <= LOADED_RADIUS; z += 16)
            {
                if (!world.getChunkManager().isChunkLoaded((pos.getX() + x) >> 4, (pos.getZ() + z) >> 4))
                {
                    return false;
                }
            }
        }

        return true;
    }

    private static void fill(MinecraftClient mc)
    {
        Entity entity = mc.getCameraEntity();

        if (entity == null || !mc.world.isRaining())
        {
            return;
        }

        ParticleManager manager = mc.particleManager;
        ParticleManagerAccessor accessor = (ParticleManagerAccessor) manager;
        Map<ParticleTextureSheet, Queue<Particle>> particles = accessor.bbs$getParticles();
        Queue<Particle> added = accessor.bbs$getNewParticles();

        for (Queue<Particle> queue : particles.values())
        {
            queue.removeIf(FilmRain::isWeather);
        }

        added.removeIf(FilmRain::isWeather);
        filling = true;

        try
        {
            for (int i = 0; i < FILL_PASSES; i++)
            {
                update.invoke(null, mc.world, entity, 0F);
            }
        }
        catch (ReflectiveOperationException e)
        {
            update = null;

            System.err.println("[BBS] Rain could not be placed around the film camera: " + e);
        }
        finally
        {
            filling = false;
        }

        for (Particle particle : added)
        {
            Queue<Particle> queue = particles.get(particle.getType());

            if (queue != null && isWeather(particle))
            {
                ParticleAccessor access = (ParticleAccessor) particle;

                access.bbs$setAlpha(1F);
                access.bbs$setAge(FILL_AGE);
                queue.add(particle);
            }
        }

        added.removeIf((particle) -> isWeather(particle) && particles.containsKey(particle.getType()));
    }

    private static boolean isWeather(Particle particle)
    {
        return particle.getClass().getName().startsWith(PACKAGE);
    }

    private static Method findUpdate()
    {
        if (!searched)
        {
            searched = true;

            if (FabricLoader.getInstance().isModLoaded("particlerain"))
            {
                try
                {
                    update = Class.forName(PACKAGE + "WeatherParticleSpawner").getMethod("update", ClientWorld.class, Entity.class, float.class);
                }
                catch (ReflectiveOperationException | LinkageError e)
                {
                    System.err.println("[BBS] This Particle Rain version cannot follow the film camera on cuts: " + e);
                }
            }
        }

        return update;
    }

    public static void pausePlayerCulling()
    {
        if (!isActive() || !findCulling())
        {
            return;
        }

        try
        {
            Object config = cullingInstance.get(null);

            if (config != null && culling.getBoolean(config))
            {
                culling.setBoolean(config, false);

                pausedConfig = config;
            }
        }
        catch (IllegalAccessException e)
        {
            culling = null;
        }
    }

    public static void resumePlayerCulling()
    {
        if (pausedConfig == null)
        {
            return;
        }

        try
        {
            culling.setBoolean(pausedConfig, true);
        }
        catch (IllegalAccessException e)
        {
            culling = null;
        }

        pausedConfig = null;
    }

    private static boolean findCulling()
    {
        if (!searchedCulling)
        {
            searchedCulling = true;

            try
            {
                Class<?> config = Class.forName("sp.SPConfig");

                culling = config.getField("smartCameraCulling");
                cullingInstance = config.getField("instance");
            }
            catch (ReflectiveOperationException | LinkageError e)
            {
                culling = null;
            }
        }

        return culling != null && cullingInstance != null;
    }
}
