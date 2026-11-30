package mchorse.bbs_mod.dev;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.forms.FormPortals;
import mchorse.bbs_mod.ui.film.PostFxRenderer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.server.MinecraftServer;
import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.config.Configurator;

public final class DevTools
{
    public enum TickMode
    {
        NORMAL(0F),
        SLOW_10_TPS(10F),
        LOCKED_20_TPS(20F),
        TURBO_60_TPS(60F);

        public final float tps;

        TickMode(float tps)
        {
            this.tps = tps;
        }
    }

    public enum LogLevel
    {
        INFO(Level.INFO),
        DEBUG(Level.DEBUG),
        TRACE(Level.TRACE),
        SILENT(Level.WARN);

        public final Level level;

        LogLevel(Level level)
        {
            this.level = level;
        }
    }

    private static final String[] LOGGERS = {"bbs_mod", "mchorse.bbs_mod", "mchorse.bbs", "qualet", "org.qualet"};

    private static TickMode tickMode = TickMode.NORMAL;
    private static MinecraftServer overriddenServer;
    private static float originalRate;
    private static boolean registered;

    private DevTools()
    {}

    public static void init()
    {
        if (registered)
        {
            return;
        }

        registered = true;

        ClientTickEvents.END_CLIENT_TICK.register((client) -> updateTicks(client));
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.CLIENT_STARTED.register((client) -> DevStageBadge.refreshWindowTitle());

        if (DevAccessGuard.hasAccess())
        {
            applyLogLevel(DevConfig.getLogLevel());
        }
    }

    public static void purgeBuffers()
    {
        PostFxRenderer.purge();
        FormPortals.purge();
        BBSModClient.getFramebuffers().purgePool();

        BBSMod.LOGGER.info("[BBS/dev] Purged VRAM: post-fx scratch and depth buffers, portal scene buffer and pooled form framebuffers");
    }

    public static TickMode getTickMode()
    {
        return tickMode;
    }

    public static void setTickMode(TickMode mode)
    {
        tickMode = mode;

        BBSMod.LOGGER.info("[BBS/dev] Simulated TPS: {}", mode);
        updateTicks(MinecraftClient.getInstance());
    }

    private static void updateTicks(MinecraftClient client)
    {
        MinecraftServer server = client.getServer();
        TickMode mode = DevAccessGuard.hasAccess() ? tickMode : TickMode.NORMAL;

        if (overriddenServer != null && overriddenServer != server)
        {
            overriddenServer = null;
        }

        if (server == null)
        {
            return;
        }

        if (mode == TickMode.NORMAL)
        {
            if (overriddenServer == server)
            {
                server.getTickManager().setTickRate(originalRate);
                overriddenServer = null;
            }

            return;
        }

        if (overriddenServer != server)
        {
            originalRate = server.getTickManager().getTickRate();
            overriddenServer = server;
        }

        if (server.getTickManager().getTickRate() != mode.tps)
        {
            server.getTickManager().setTickRate(mode.tps);
        }
    }

    public static void applyLogLevel(LogLevel level)
    {
        for (String name : LOGGERS)
        {
            Configurator.setLevel(name, level.level);
        }

        BBSMod.LOGGER.info("[BBS/dev] Log verbosity: {}", level);
    }
}
