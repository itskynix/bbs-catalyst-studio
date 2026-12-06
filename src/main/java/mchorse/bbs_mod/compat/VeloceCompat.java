package mchorse.bbs_mod.compat;

import net.fabricmc.loader.api.FabricLoader;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class VeloceCompat
{
    @FunctionalInterface
    public interface Scope extends AutoCloseable
    {
        Scope NO_OP = () -> {};

        @Override
        void close();
    }

    private static final String VELOCE_MOD_ID = "veloce";
    private static final String VELOCE_API_CLASS = "org.kynix.veloce.api.VeloceApi";
    private static final String VELOCE_SCOPE_CLASS = "org.kynix.veloce.api.VeloceScope";

    private static final boolean AVAILABLE;
    private static final MethodHandle ENTER_PORTAL_OR_POSTFX;
    private static final MethodHandle ENTER_RECORDING_OR_EXPORT;
    private static final MethodHandle ENTER_REPLAY_PLAYBACK;
    private static final MethodHandle ENTER_TRIGGER_FLOW;
    private static final MethodHandle OBSERVE_TIMELINE_STEP;

    static
    {
        boolean available = false;
        MethodHandle portalOrPostFx = null;
        MethodHandle recordingOrExport = null;
        MethodHandle replayPlayback = null;
        MethodHandle triggerFlow = null;
        MethodHandle observeStep = null;

        try
        {
            if (FabricLoader.getInstance().isModLoaded(VELOCE_MOD_ID))
            {
                Class<?> apiClass = Class.forName(VELOCE_API_CLASS);
                Class<?> scopeClass = Class.forName(VELOCE_SCOPE_CLASS);
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                MethodType scopeType = MethodType.methodType(scopeClass);

                portalOrPostFx = lookup.findStatic(apiClass, "enterPortalOrPostFxScope", scopeType);
                recordingOrExport = lookup.findStatic(apiClass, "enterRecordingOrExportScope", scopeType);
                replayPlayback = lookup.findStatic(apiClass, "enterReplayPlaybackScope", scopeType);
                triggerFlow = lookup.findStatic(apiClass, "enterTriggerFlowScope", scopeType);
                observeStep = lookup.findStatic(
                    apiClass,
                    "observeTimelineStep",
                    MethodType.methodType(void.class, long.class, float.class)
                );
                available = true;
            }
        }
        catch (Throwable ignored)
        {
            available = false;
            portalOrPostFx = null;
            recordingOrExport = null;
            replayPlayback = null;
            triggerFlow = null;
            observeStep = null;
        }

        AVAILABLE = available;
        ENTER_PORTAL_OR_POSTFX = portalOrPostFx;
        ENTER_RECORDING_OR_EXPORT = recordingOrExport;
        ENTER_REPLAY_PLAYBACK = replayPlayback;
        ENTER_TRIGGER_FLOW = triggerFlow;
        OBSERVE_TIMELINE_STEP = observeStep;
    }

    private VeloceCompat()
    {}

    public static boolean isAvailable()
    {
        return AVAILABLE;
    }

    public static Scope enterPortalOrPostFxScope()
    {
        return invokeScope(ENTER_PORTAL_OR_POSTFX);
    }

    public static Scope enterRecordingOrExportScope()
    {
        return invokeScope(ENTER_RECORDING_OR_EXPORT);
    }

    public static Scope enterReplayPlaybackScope()
    {
        return invokeScope(ENTER_REPLAY_PLAYBACK);
    }

    public static Scope enterTriggerFlowScope()
    {
        return invokeScope(ENTER_TRIGGER_FLOW);
    }

    public static void observeTimelineStep(long ticks, float transition)
    {
        if (!AVAILABLE || OBSERVE_TIMELINE_STEP == null)
        {
            return;
        }

        try
        {
            OBSERVE_TIMELINE_STEP.invokeExact(ticks, transition);
        }
        catch (Throwable ignored)
        {}
    }

    private static Scope invokeScope(MethodHandle handle)
    {
        if (!AVAILABLE || handle == null)
        {
            return Scope.NO_OP;
        }

        try
        {
            Object rawScope = handle.invoke();

            if (rawScope instanceof AutoCloseable closeable)
            {
                return () ->
                {
                    try
                    {
                        closeable.close();
                    }
                    catch (Throwable ignored)
                    {}
                };
            }
        }
        catch (Throwable ignored)
        {}

        return Scope.NO_OP;
    }
}
