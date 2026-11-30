package mchorse.bbs_mod.dev;

import mchorse.bbs_mod.BBSMod;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.session.Session;

import java.io.File;
import java.util.UUID;

public final class DevAccessGuard
{
    private static final UUID DEV_UUID = UUID.fromString("5668a2b6-edb2-48cf-90cb-f72d4e40f47f");
    private static final String DEV_NICK = "ItsKynix";
    private static final long RECHECK_MS = 2000L;

    private static long checkedAt = Long.MIN_VALUE;
    private static boolean cached;

    private DevAccessGuard()
    {}

    public static boolean hasAccess()
    {
        long now = System.currentTimeMillis();

        if (now - checkedAt > RECHECK_MS)
        {
            checkedAt = now;

            try
            {
                cached = compute();
            }
            catch (Throwable e)
            {
                cached = false;
            }
        }

        return cached;
    }

    private static boolean compute()
    {
        return evaluate(false);
    }

    public static void logDiagnostics()
    {
        cached = evaluate(true);
        checkedAt = System.currentTimeMillis();
    }

    private static boolean evaluate(boolean log)
    {
        Session session = MinecraftClient.getInstance().getSession();
        String nick = session == null ? null : session.getUsername();
        UUID uuid = session == null ? null : session.getUuidOrNull();
        boolean who = session != null && (DEV_UUID.equals(uuid) || DEV_NICK.equalsIgnoreCase(nick));
        File developer = BBSMod.getGamePath("bbs/.developer");
        File lock = BBSMod.getGamePath("bbs/.dev_lock");
        boolean exists = developer.isFile() || lock.isFile();

        if (who && !exists)
        {
            try
            {
                developer.getParentFile().mkdirs();
                exists = developer.createNewFile() || developer.isFile();
            }
            catch (Exception e)
            {
                exists = false;
            }
        }

        if (log)
        {
            BBSMod.LOGGER.info("[BBS/DevGuard] Session Nick: {}, Session UUID: {}, File Exists: {}, Access Granted: {}", nick, uuid, exists, who);
        }

        return who;
    }

    public static boolean externalIrlModLoaded()
    {
        FabricLoader loader = FabricLoader.getInstance();

        return loader.isModLoaded("irlights") || loader.isModLoaded("irlcore");
    }
}
