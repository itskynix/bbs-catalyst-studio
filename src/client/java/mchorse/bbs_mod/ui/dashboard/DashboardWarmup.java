package mchorse.bbs_mod.ui.dashboard;

import mchorse.bbs_mod.BBSModClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DownloadingTerrainScreen;
import net.minecraft.client.gui.screen.ProgressScreen;
import net.minecraft.client.gui.screen.Screen;
//? if >=1.20.4 {
import net.minecraft.client.gui.screen.world.LevelLoadingScreen;
//?} else {
/*import net.minecraft.client.gui.screen.LevelLoadingScreen;
*///?}

/**
 * Builds the dashboard ahead of the user asking for it.
 *
 * <p>The dashboard is built the first time it is opened, and the whole of it lands in that
 * one frame — the key is pressed, and the game stops for as long as every panel takes. The
 * work itself is unavoidable, but the moment isn't: this moves it to where the player is
 * already waiting, one {@link UIDashboard#buildNextStep() step} at a time.</p>
 *
 * <p>The moment worth having is the world still loading: nobody is looking at anything but a
 * progress bar, so building takes as much of the tick as it is given.
 * The terrain screen stays up until building finishes, including on a quick join. If a
 * custom loading screen bypasses it, leftovers are picked up one step at a time.</p>
 *
 * <p>Panels touch the UI and OpenGL, so every step runs on the render thread, the same as it
 * always did — this only moves it earlier, never off the thread.</p>
 */
public class DashboardWarmup
{
    private static final long BUDGET = 20L * 1_000_000L;

    private static final int DELAY = 40;

    private static final int EVERY = 5;

    private static int ticks;
    private static boolean done;

    public static void reset()
    {
        ticks = 0;
        done = false;
    }

    public static boolean shouldKeepLoading(MinecraftClient mc)
    {
        return !done && mc.world != null && mc.player != null && mc.getCameraEntity() != null;
    }

    public static void tick(MinecraftClient mc)
    {
        if (done || mc.world == null || mc.player == null || mc.getCameraEntity() == null)
        {
            return;
        }

        if (isLoading(mc.currentScreen))
        {
            long deadline = System.nanoTime() + BUDGET;

            do
            {
                done = !buildStep();
            }
            while (!done && System.nanoTime() < deadline);

            return;
        }

        if (mc.currentScreen != null || mc.isPaused())
        {
            return;
        }

        ticks += 1;

        if (ticks < DELAY || (ticks - DELAY) % EVERY != 0)
        {
            return;
        }

        done = !buildStep();
    }

    private static boolean buildStep()
    {
        return BBSModClient.getUnfinishedDashboard().buildNextStep();
    }

    private static boolean isLoading(Screen screen)
    {
        return screen instanceof DownloadingTerrainScreen
            || screen instanceof LevelLoadingScreen
            || screen instanceof ProgressScreen;
    }
}
