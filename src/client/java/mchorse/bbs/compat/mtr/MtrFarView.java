package mchorse.bbs.compat.mtr;

import com.mojang.logging.LogUtils;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.UUID;

public final class MtrFarView
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final boolean MTR_LOADED = FabricLoader.getInstance().isModLoaded("mtr");

    private static boolean requestFailed;
    private static boolean pumpFailed;

    public static void request()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (!MTR_LOADED || requestFailed || mc.player == null)
        {
            return;
        }

        try
        {
            BlockPos block = mc.gameRenderer.getCamera().getBlockPos();
            Class<?> position = Class.forName("org.mtr.core.data.Position");
            Class<?> clientData = Class.forName("org.mtr.core.data.ClientData");
            Class<?> dataRequest = Class.forName("org.mtr.core.operation.DataRequest");
            Object at = position.getConstructor(long.class, long.class, long.class).newInstance((long) block.getX(), (long) block.getY(), (long) block.getZ());
            Object request = dataRequest.getConstructor(UUID.class, position, long.class).newInstance(mc.player.getUuid(), at, mc.options.getClampedViewDistance() * 16L);
            Object data = Class.forName("org.mtr.mod.client.MinecraftClientData").getMethod("getInstance").invoke(null);

            dataRequest.getMethod("writeExistingIds", clientData).invoke(request, data);

            Object packet = Class.forName("org.mtr.mod.packet.PacketRequestData").getConstructor(dataRequest).newInstance(request);
            Object registry = Class.forName("org.mtr.mod.InitClient").getField("REGISTRY_CLIENT").get(null);

            registry.getClass().getMethod("sendPacketToServer", Class.forName("org.mtr.mapping.registry.PacketHandler")).invoke(registry, packet);
        }
        catch (Throwable e)
        {
            requestFailed = true;
            LOGGER.warn("Could not ask MTR for the rails around the film camera", e);
        }
    }

    public static void pump()
    {
        if (!MTR_LOADED || pumpFailed)
        {
            return;
        }

        try
        {
            Object server = Class.forName("org.mtr.mod.config.Config").getMethod("getServer").invoke(null);
            Method threaded = server.getClass().getMethod("getUseThreadedSimulation");

            if ((boolean) threaded.invoke(server))
            {
                return;
            }

            Field main = Class.forName("org.mtr.mod.Init").getDeclaredField("main");

            main.setAccessible(true);

            Object simulation = main.get(null);

            if (simulation != null)
            {
                simulation.getClass().getMethod("manualTick").invoke(simulation);
            }
        }
        catch (Throwable e)
        {
            pumpFailed = true;
            LOGGER.warn("Could not keep MTR running while the film camera waits for chunks", e);
        }
    }
}
