package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.recap.UIRecapPanel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.MessageScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.text.Text;
import net.minecraft.util.WorldSavePath;

public final class RecapWorlds
{
    public record Info(String key, String name, String target, boolean singleplayer)
    {}

    private static final int PENDING_TIMEOUT = 20 * 120;

    private static RecapRecord pending;
    private static int pendingTicks;
    private static int readyTicks;

    private static final int READY_TICKS = 10;

    private RecapWorlds()
    {}

    public static Info current()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        if (mc.world == null)
        {
            return null;
        }

        if (mc.getServer() != null)
        {
            String folder = mc.getServer().getSavePath(WorldSavePath.ROOT).normalize().getFileName().toString();

            return new Info("sp:" + folder, mc.getServer().getSaveProperties().getLevelName(), folder, true);
        }

        ServerInfo server = mc.getCurrentServerEntry();

        if (server != null)
        {
            return new Info("mp:" + server.address, server.name, server.address, false);
        }

        return null;
    }

    public static boolean isCurrent(RecapRecord record)
    {
        Info info = current();

        return info != null && info.key().equals(record.worldKey);
    }

    public static boolean canReach(RecapRecord record)
    {
        if (record.worldTarget.isEmpty())
        {
            return false;
        }

        return !record.singleplayer || MinecraftClient.getInstance().getLevelStorage().levelExists(record.worldTarget);
    }

    public static void travel(RecapRecord record)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        pending = record;
        pendingTicks = 0;
        readyTicks = 0;

        mc.send(() ->
        {
            try
            {
                RecapScene.reset();

                if (mc.world != null)
                {
                    boolean local = mc.isInSingleplayer();

                    mc.world.disconnect();

                    if (local)
                    {
                        mc.disconnect(new MessageScreen(Text.translatable("menu.savingLevel")));
                    }
                    else
                    {
                        mc.disconnect();
                    }
                }
            }
            catch (Throwable e)
            {
                pending = null;
                BBSMod.LOGGER.error("Could not leave the world for a recap", e);
                mc.setScreen(new TitleScreen());

                return;
            }

            mc.send(() -> start(mc, record));
        });
    }

    private static void start(MinecraftClient mc, RecapRecord record)
    {
        try
        {
            if (mc.world != null)
            {
                pending = null;

                return;
            }

            if (record.singleplayer)
            {
                mc.createIntegratedServerLoader().start(record.worldTarget, () ->
                {
                    pending = null;
                    mc.setScreen(new TitleScreen());
                });
            }
            else
            {
                ServerInfo info = new ServerInfo(record.worldName, record.worldTarget, ServerInfo.ServerType.OTHER);

                //? if >=1.21 {
                /*ConnectScreen.connect(new TitleScreen(), mc, ServerAddress.parse(record.worldTarget), info, false, null);
                *///?} else {
                ConnectScreen.connect(new TitleScreen(), mc, ServerAddress.parse(record.worldTarget), info, false);
                //?}
            }
        }
        catch (Throwable e)
        {
            pending = null;
            BBSMod.LOGGER.error("Could not enter the world of a recap", e);
            mc.setScreen(new TitleScreen());
        }
    }

    public static void tick(MinecraftClient mc)
    {
        if (pending == null)
        {
            return;
        }

        if (++pendingTicks > PENDING_TIMEOUT)
        {
            pending = null;

            return;
        }

        if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null || mc.getNetworkHandler().getWorld() == null || mc.currentScreen != null)
        {
            readyTicks = 0;

            return;
        }

        if (++readyTicks < READY_TICKS)
        {
            return;
        }

        RecapRecord record = RecapStore.reload(pending);

        pending = null;

        if (record == null || !isCurrent(record))
        {
            return;
        }

        UIDashboard dashboard = BBSModClient.getDashboard();
        UIRecapPanel panel = dashboard.getPanel(UIRecapPanel.class);

        dashboard.setPanel(panel);
        panel.openEditor(record);
        UIScreen.open(dashboard);
    }
}
