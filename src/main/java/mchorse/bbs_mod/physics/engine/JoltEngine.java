package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.Jolt;
import mchorse.bbs_mod.physics.BBSPhysics;

public final class JoltEngine
{
    private static boolean attempted;
    private static boolean available;

    private JoltEngine()
    {}

    public static boolean available()
    {
        if (!attempted)
        {
            attempted = true;

            try
            {
                initialize();

                available = true;
            }
            catch (Throwable e)
            {
                BBSPhysics.LOGGER.error("Jolt failed to start, so physics is unavailable!", e);
            }
        }

        return available;
    }

    private static void initialize() throws Exception
    {
        JoltNatives.load();

        Jolt.registerDefaultAllocator();

        Jolt.installDefaultAssertCallback();
        Jolt.installDefaultTraceCallback();

        if (!Jolt.newFactory())
        {
            throw new IllegalStateException("Jolt refused to create its object factory.");
        }

        Jolt.registerTypes();

        BBSPhysics.LOGGER.info("Jolt Physics {} ({}) is up.", Jolt.versionString(), Jolt.buildType());
    }
}
