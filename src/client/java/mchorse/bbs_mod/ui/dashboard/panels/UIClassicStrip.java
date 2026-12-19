package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.menu.UIMusicButton;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.ArrayList;
import java.util.List;

public class UIClassicStrip extends UIElement
{
    public static final int WIDTH = 20;

    private static final int DIM = 0x66ffffff;

    private final UIDashboard dashboard;
    private final List<Slot> slots = new ArrayList<>();

    private static class Slot
    {
        public final Class<? extends UIDashboardPanel> target;
        public final UIIcon icon;

        public Slot(Class<? extends UIDashboardPanel> target, UIIcon icon)
        {
            this.target = target;
            this.icon = icon;
        }
    }

    public UIClassicStrip(UIDashboard dashboard)
    {
        this.dashboard = dashboard;

        List<ClassicTargets.Target> targets = ClassicTargets.list();

        for (int i = 0; i < targets.size(); i++)
        {
            ClassicTargets.Target target = targets.get(i);
            Class<? extends UIDashboardPanel> panel = target.panel();
            UIIcon icon = new UIIcon(target.icon(), (b) -> this.dashboard.openPanelTarget(panel));

            icon.tooltip(target.tooltip(i), Direction.RIGHT);
            icon.relative(this).x(0).y(i * WIDTH).wh(WIDTH, WIDTH);
            this.add(icon);
            this.slots.add(new Slot(panel, icon));
        }

        UIIcon selectors = new UIIcon(Icons.PROPERTIES, (b) -> this.dashboard.openSelectors());
        UIMusicButton music = new UIMusicButton();
        UIIcon fullscreen = new UIIcon(Icons.FULLSCREEN, (b) -> this.dashboard.getPanels().setFocusMode(true));
        UIIcon gear = new UIIcon(Icons.GEAR, (b) -> this.dashboard.openGearMenu(this.getContext(), b.area.ex() + 1, b.area.y));

        selectors.tooltip(UIKeys.SELECTORS_TITLE, Direction.RIGHT);
        music.tooltip(L10n.lang("bbs.ui.dashboard.music_button"), Direction.RIGHT);
        fullscreen.tooltip(L10n.lang("bbs.ui.dashboard.focus_enter"), Direction.RIGHT);
        gear.tooltip(UIKeys.CONFIG_TITLE, Direction.RIGHT);

        selectors.relative(this).x(0).y(1F, -WIDTH * 4).wh(WIDTH, WIDTH);
        music.relative(this).x(0).y(1F, -WIDTH * 3).wh(WIDTH, WIDTH);
        fullscreen.relative(this).x(0).y(1F, -WIDTH * 2).wh(WIDTH, WIDTH);
        gear.relative(this).x(0).y(1F, -WIDTH).wh(WIDTH, WIDTH);

        this.add(selectors, music, fullscreen, gear);
    }

    @Override
    public void render(UIContext context)
    {
        ClassicTheme.strip(context.batcher, this.area);

        UIDashboardPanel current = this.dashboard.getPanels().panel;

        for (Slot slot : this.slots)
        {
            boolean locked = UICentralHubScreen.isLocked(slot.target);

            slot.icon.iconColor(locked ? DIM : Colors.WHITE);

            if (current != null && current.getClass() == slot.target)
            {
                ClassicTheme.stripSelected(context.batcher, slot.icon.area.x - 1, slot.icon.area.y - 1, slot.icon.area.ex() + 1, slot.icon.area.ey() + 1);
            }
        }

        super.render(context);
    }
}
