package mchorse.bbs_mod.nav;

public final class NavPreview
{
    private static boolean visible;

    private NavPreview()
    {}

    public static boolean isVisible()
    {
        return visible;
    }

    public static void toggle()
    {
        visible = !visible;

        NavigationWandController.notify((visible ? mchorse.bbs_mod.ui.UIKeys.NAV_WAND_PREVIEW_ON : mchorse.bbs_mod.ui.UIKeys.NAV_WAND_PREVIEW_OFF).get());
    }
}
