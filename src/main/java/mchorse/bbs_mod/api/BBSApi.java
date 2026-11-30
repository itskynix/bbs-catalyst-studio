package mchorse.bbs_mod.api;

import net.fabricmc.loader.api.FabricLoader;

public final class BBSApi
{
    public static final int VERSION = 2;

    private BBSApi()
    {}

    public static String getModVersion()
    {
        return FabricLoader.getInstance()
            .getModContainer("bbs")
            .map((container) -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    }

    public static boolean isAtLeast(int version)
    {
        return VERSION >= version;
    }

    public static void requireVersion(String modId, int version)
    {
        if (!isAtLeast(version))
        {
            throw new IllegalStateException(modId + " requires BBS addon API version " + version
                + ", but this BBS (" + getModVersion() + ") provides " + VERSION
                + ". Update BBS, or install a build of " + modId + " made for it.");
        }
    }
}
