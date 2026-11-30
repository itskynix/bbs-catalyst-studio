package mchorse.bbs_mod.ui.structures;

import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;

import java.util.function.BiConsumer;

public class UIStructureSaveMenu extends UIBaseMenu
{
    private static final int WIDTH = 520;
    private static final int HEIGHT = 300;

    private final String name;
    private final BiConsumer<String, Boolean> callback;

    public UIStructureSaveMenu(String name, BiConsumer<String, Boolean> callback)
    {
        this.name = name;
        this.callback = callback;
    }

    @Override
    public void onOpen(UIBaseMenu oldMenu)
    {
        super.onOpen(oldMenu);

        UIStructureSavePanel panel = new UIStructureSavePanel(this.name, this.callback);

        panel.onClose((e) -> this.closeThisMenu());

        UIOverlay.addOverlay(this.context, panel, WIDTH, HEIGHT);
    }
}
