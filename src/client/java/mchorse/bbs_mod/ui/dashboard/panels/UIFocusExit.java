package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.utils.colors.Colors;

/**
 * The way back out of the full screen view for the mouse: nothing to see until the pointer touches
 * the middle of the screen's top edge, then a small button there. Escape does the same.
 */
public class UIFocusExit extends UIElement
{
    public static final int WIDTH = 150;
    public static final int HEIGHT = 18;
    /* How close to the edge the pointer comes to call it up */
    private static final int REACH = 3;

    private final Runnable exit;
    private boolean revealed;

    public UIFocusExit(Runnable exit)
    {
        this.exit = exit;
        this.setVisible(false);
    }

    @Override
    public boolean subMouseClicked(UIContext context)
    {
        if (this.revealed && context.mouseButton == 0 && this.area.isInside(context))
        {
            this.revealed = false;
            this.exit.run();

            return true;
        }

        return super.subMouseClicked(context);
    }

    @Override
    public void render(UIContext context)
    {
        boolean inside = this.area.isInside(context.mouseX, context.mouseY);

        this.revealed = inside && (this.revealed || context.mouseY - this.area.y <= REACH);

        if (this.revealed)
        {
            String label = L10n.lang("bbs.ui.dashboard.focus_exit").get();

            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.chromeSurface());
            context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), Colors.A100 | BBSSettings.primaryColor.get());
            context.batcher.textShadow(label, this.area.mx() - context.batcher.getFont().getWidth(label) / 2, this.area.my(context.batcher.getFont().getHeight()), Colors.WHITE);
        }

        super.render(context);
    }
}
