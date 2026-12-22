package mchorse.bbs_mod.utils.iris;

import mchorse.bbs_mod.client.BBSRendering;
import net.minecraft.client.MinecraftClient;

import java.util.List;

public class ShaderPackDirector
{
    public static final String OFF = "(off)";

    private static final long SCRUB_DELAY = 400L;
    private static final int WARM_UP = 24;
    private static final int MIN_FRAMES = 4;
    private static final long HOLD_LIMIT = 60_000L;

    private static boolean active;
    private static boolean scheduled;
    private static String failed;
    private static String pending;
    private static long pendingSince;

    private static boolean settling;
    private static int frames;
    private static int warmed;
    private static long holdSince;
    private static boolean hold;

    public static List<String> getPacks()
    {
        return BBSRendering.isIrisLoaded() ? IrisUtils.getPackNames() : List.of();
    }

    public static boolean update(String request, boolean immediate, boolean recording)
    {
        if (!BBSRendering.isIrisLoaded() || (request == null && !active))
        {
            return true;
        }

        String own = IrisUtils.getOwnPack();
        String current = IrisUtils.getCurrentPack();
        String target = request == null || request.isEmpty() ? own : request;
        boolean ready = true;

        if (!target.equals(failed))
        {
            failed = null;
        }

        if (!target.equals(current) && failed == null)
        {
            ready = false;
            schedule(target, immediate);
        }
        else
        {
            pending = null;
            active = request != null || !current.equals(own);

            if (settling)
            {
                ready = settle();
            }
        }

        if (ready || !recording)
        {
            hold = false;
            holdSince = 0L;

            return true;
        }

        return !hold();
    }

    public static boolean takeHold()
    {
        boolean held = hold;

        hold = false;

        return held;
    }

    private static void schedule(String target, boolean immediate)
    {
        long now = System.currentTimeMillis();

        if (!target.equals(pending))
        {
            pending = target;
            pendingSince = now;
        }

        if (!scheduled && (immediate || now - pendingSince >= SCRUB_DELAY))
        {
            scheduled = true;

            MinecraftClient.getInstance().send(() -> apply(target));
        }
    }

    private static void apply(String target)
    {
        scheduled = false;
        pending = null;
        active = true;

        if (!IrisUtils.switchPack(target))
        {
            failed = target;
        }

        settling = true;
        frames = 0;
        warmed = 0;
    }

    private static boolean settle()
    {
        frames += 1;

        if (frames < MIN_FRAMES || !MinecraftClient.getInstance().worldRenderer.isTerrainRenderComplete())
        {
            return false;
        }

        warmed += 1;
        settling = warmed < WARM_UP;

        return !settling;
    }

    private static boolean hold()
    {
        long now = System.currentTimeMillis();

        if (holdSince == 0L)
        {
            holdSince = now;
        }

        if (now - holdSince > HOLD_LIMIT)
        {
            System.err.println("[BBS] A shader pack change took too long to settle; the video goes on with the frame as it is");
            settling = false;
            holdSince = 0L;

            return false;
        }

        hold = true;

        return true;
    }
}
