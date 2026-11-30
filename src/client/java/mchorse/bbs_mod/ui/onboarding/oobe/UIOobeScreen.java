package mchorse.bbs_mod.ui.onboarding.oobe;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UICentralHubPanel;
import mchorse.bbs_mod.ui.framework.UIScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.text.Text;

public class UIOobeScreen extends UIScreen
{
    public UIOobeScreen(Runnable onComplete)
    {
        super(Text.literal("Blockbuster Catalyst Studio"), new UIOobeMenu(onComplete));
    }

    public static void openHub(MinecraftClient mc)
    {
        try
        {
            UIDashboard dashboard = BBSModClient.getDashboard();

            dashboard.setPanel(dashboard.getPanel(UICentralHubPanel.class));
            UIScreen.open(dashboard);
        }
        catch (Throwable e)
        {
            BBSMod.LOGGER.error("The Central Hub could not be opened", e);
            mc.setScreen(new TitleScreen());
        }
    }

    public static void rerun(MinecraftClient mc)
    {
        Screen previous = mc.currentScreen;

        mc.setScreen(new UIOobeScreen(() -> mc.setScreen(previous)));
    }
}
