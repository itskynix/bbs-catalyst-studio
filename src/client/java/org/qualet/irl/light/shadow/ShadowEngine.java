package org.qualet.irl.light.shadow;

public final class ShadowEngine
{
    private static volatile ShadowCasterSource source;
    private static volatile ShadowConfig config = ShadowConfig.DEFAULTS;
    private static volatile ShadowBakeProbe bakeProbe;

    private ShadowEngine()
    {}

    public static void install(ShadowCasterSource src, ShadowConfig cfg)
    {
        source = src;
        config = (cfg != null) ? cfg : ShadowConfig.DEFAULTS;
    }

    public static ShadowCasterSource source()
    {
        ShadowCasterSource s = source;
        if (s == null)
        {
            throw new IllegalStateException(
                "ShadowCasterSource not installed — call ShadowEngine.install(...) at client init");
        }
        return s;
    }

    public static ShadowConfig config()
    {
        return config;
    }

    public static void installBakeProbe(ShadowBakeProbe probe)
    {
        bakeProbe = probe;
    }

    public static ShadowBakeProbe bakeProbe()
    {
        return bakeProbe;
    }
}
