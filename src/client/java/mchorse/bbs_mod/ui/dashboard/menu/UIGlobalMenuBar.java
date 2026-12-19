package mchorse.bbs_mod.ui.dashboard.menu;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.buttons.UIIcon;
import mchorse.bbs_mod.utils.Direction;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UICentralHubPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIEditorDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.bar.UIPanelActionBar;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.utils.Batcher2D;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.BrandLogo;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import mchorse.bbs_mod.utils.colors.Colors;

import java.util.function.Consumer;

public class UIGlobalMenuBar extends UIElement
{
    public static final int HEIGHT = UIMenuBarItem.HEIGHT;

    private static final int TEXT_PADDING = 14;
    private static final int LEFT_MARGIN = 4;
    private static final int LOGO_SIZE = 14;

    private final UIDashboard dashboard;

    private final UIMenuBarItem file;
    private final UIMenuBarItem edit;
    private final UIMenuBarItem window;
    private final UIMenuBarItem tools;
    private final UIMenuBarItem help;

    private static final int END_WIDTH = HEIGHT * 2 + 2;
    private static final int CLASSIC_END = 2;
    private static final int CLASSIC_ICON = 20;

    private final UIIcon newIcon;
    private final UIIcon openIcon;
    private final UIIcon editIcon;
    private final UIIcon toolsIcon;
    private final UIMusicButton music;
    private final UIIcon fullscreen;

    private boolean classicMode;
    private boolean lastTools;

    private UIDashboardPanel panel;
    private IGlobalMenuProvider provider;

    private UIPanelActionBar borrowed;
    private UIElement borrowedHome;

    public UIGlobalMenuBar(UIDashboard dashboard)
    {
        this.dashboard = dashboard;

        this.file = this.item(UIKeys.MENU_FILE, this::fillFileMenu);
        this.edit = this.item(UIKeys.MENU_EDIT, this::fillEditMenu);
        this.window = this.item(UIKeys.MENU_WINDOW, this::fillWindowMenu);
        this.tools = this.item(UIKeys.MENU_TOOLS, this::fillToolsMenu);
        this.help = this.item(UIKeys.MENU_HELP, this::fillHelpMenu);

        this.music = new UIMusicButton();
        this.fullscreen = new UIIcon(Icons.FULLSCREEN, (b) -> this.dashboard.getPanels().setFocusMode(true));

        this.fullscreen.tooltip(L10n.lang("bbs.ui.dashboard.focus_enter"), Direction.BOTTOM);
        this.music.relative(this).x(1F, -HEIGHT * 2).y(0).wh(HEIGHT, HEIGHT);
        this.fullscreen.relative(this).x(1F, -HEIGHT).y(0).wh(HEIGHT, HEIGHT);
        this.add(this.music, this.fullscreen);

        this.newIcon = new UIIcon(Icons.ADD, (b) ->
        {
            if (this.panel instanceof UIEditorDashboardPanel editor)
            {
                editor.addNewData(this.getContext());
            }
        });
        this.openIcon = new UIIcon(Icons.FOLDER, (b) ->
        {
            if (this.panel instanceof UIEditorDashboardPanel editor)
            {
                editor.tabs.addTab();
            }
        });

        this.newIcon.setVisible(false);
        this.openIcon.setVisible(false);
        this.add(this.newIcon, this.openIcon);

        this.editIcon = new UIIcon(Icons.EDIT, (b) -> this.getContext().replaceContextMenu(this::fillEditMenu, b.area.x, b.area.ey() + 1));
        this.toolsIcon = new UIIcon(Icons.WRENCH, (b) -> this.getContext().replaceContextMenu(this::fillToolsMenu, b.area.x, b.area.ey() + 1));

        this.editIcon.tooltip(UIKeys.MENU_EDIT, Direction.BOTTOM);
        this.toolsIcon.tooltip(UIKeys.MENU_TOOLS, Direction.BOTTOM);
        this.editIcon.setVisible(false);
        this.toolsIcon.setVisible(false);
        this.add(this.editIcon, this.toolsIcon);

        this.layoutItems();
    }

    private int endWidth()
    {
        return this.classicMode ? CLASSIC_END : END_WIDTH;
    }

    private void applyVisibility()
    {
        boolean classic = this.classicMode;
        boolean hasEdit = this.provider != null && this.provider.hasEditMenu();
        boolean hasTools = this.provider != null && this.provider.hasToolsMenu();

        this.file.setVisible(!classic);
        this.window.setVisible(!classic);
        this.help.setVisible(!classic);
        this.edit.setVisible(!classic && hasEdit);
        this.tools.setVisible(!classic && hasTools);
        boolean editor = this.panel instanceof UIEditorDashboardPanel;

        this.newIcon.setVisible(classic && editor && ((UIEditorDashboardPanel) this.panel).getCreateLabel() != null);
        this.openIcon.setVisible(classic && editor);
        this.editIcon.setVisible(classic && hasEdit);
        this.toolsIcon.setVisible(classic && hasTools);
        this.music.setVisible(!classic);
        this.fullscreen.setVisible(!classic);

        this.lastTools = hasTools;
    }

    private void syncMode()
    {
        boolean classic = ClassicTheme.on();

        if (classic == this.classicMode)
        {
            return;
        }

        this.classicMode = classic;

        this.applyVisibility();

        if (this.borrowed != null)
        {
            this.borrowed.x(1F, -this.endWidth());
        }

        this.layoutItems();
        this.resize();
    }

    public void fillGearMenu(ContextMenuManager menu)
    {
        menu.action(Icons.SETTINGS, UIKeys.CONFIG_TITLE, this.dashboard::openSettings);

        if (this.provider != null)
        {
            this.provider.fillFileMenu(menu);
        }

        if (!(this.panel instanceof UICentralHubPanel))
        {
            menu.action(Icons.LAYOUT, UIKeys.MENU_FILE_BACK_TO_HUB, this.dashboard::returnToHub);
        }

        if (this.provider != null && this.provider.hasWindowMenu())
        {
            this.provider.fillWindowMenu(menu);
        }

        this.fillHelpMenu(menu);

        menu.action(Icons.CLOSE, UIKeys.MENU_FILE_EXIT, this.dashboard::closeThisMenu);
    }

    private UIMenuBarItem item(IKey label, Consumer<ContextMenuManager> filler)
    {
        UIMenuBarItem item = new UIMenuBarItem(label, (b) ->
        {
            this.getContext().replaceContextMenu(filler, b.area.x, b.area.ey() + 1);
        });

        this.add(item);

        return item;
    }

    public void setPanel(UIDashboardPanel panel)
    {
        this.returnBorrowed();

        this.panel = panel;
        this.provider = panel instanceof IGlobalMenuProvider menuProvider ? menuProvider : null;

        UIPanelActionBar actions = this.provider == null ? null : this.provider.getQuickActions();

        if (actions != null)
        {
            this.borrowedHome = actions.getParent();
            this.borrowed = actions;

            actions.attachTo(this);
            actions.x(1F, -this.endWidth());
        }

        if (this.panel instanceof UIEditorDashboardPanel editor)
        {
            IKey create = editor.getCreateLabel();

            if (create != null)
            {
                this.newIcon.tooltip(create, Direction.BOTTOM);
            }

            this.openIcon.tooltip(editor.getListLabel(), Direction.BOTTOM);
        }

        this.applyVisibility();

        this.layoutItems();
        this.resize();
    }

    private void returnBorrowed()
    {
        if (this.borrowed != null && this.borrowedHome != null)
        {
            this.borrowed.attachTo(this.borrowedHome);
        }

        this.borrowed = null;
        this.borrowedHome = null;
    }

    private void layoutItems()
    {
        if (this.classicMode)
        {
            int ix = LEFT_MARGIN;

            for (UIIcon icon : new UIIcon[] {this.newIcon, this.openIcon, this.editIcon, this.toolsIcon})
            {
                icon.relative(this).x(ix).y(0).wh(CLASSIC_ICON, HEIGHT);

                if (icon.isVisible())
                {
                    ix += CLASSIC_ICON;
                }
            }

            return;
        }

        int x = LEFT_MARGIN * 2 + LOGO_SIZE;

        for (UIMenuBarItem item : new UIMenuBarItem[] {this.file, this.edit, this.window, this.tools, this.help})
        {
            if (!item.isVisible())
            {
                continue;
            }

            int width = Batcher2D.getDefaultTextRenderer().getWidth(item.label.get()) + TEXT_PADDING;

            item.relative(this).x(x).y(0).wh(width, HEIGHT);

            x += width;
        }
    }

    @Override
    protected void afterResizeApplied()
    {
        if (this.borrowed != null)
        {
            this.borrowed.w(this.borrowed.getContentWidth());
        }

        super.afterResizeApplied();
    }

    private void fillFileMenu(ContextMenuManager menu)
    {
        if (this.provider != null)
        {
            this.provider.fillFileMenu(menu);
        }

        if (!(this.panel instanceof UICentralHubPanel))
        {
            menu.action(Icons.LAYOUT, UIKeys.MENU_FILE_BACK_TO_HUB, this.dashboard::returnToHub);
        }

        menu.action(Icons.CLOSE, UIKeys.MENU_FILE_EXIT, this.dashboard::closeThisMenu);
    }

    private void fillEditMenu(ContextMenuManager menu)
    {
        if (this.provider != null)
        {
            this.provider.fillEditMenu(menu);
        }
    }

    private void fillWindowMenu(ContextMenuManager menu)
    {
        if (this.provider != null && this.provider.hasWindowMenu())
        {
            this.provider.fillWindowMenu(menu);

            return;
        }

        menu.action(this.panel instanceof UICentralHubPanel ? Icons.CHECKMARK : Icons.GLOBE, UIKeys.MENU_WINDOW_HUB, this.dashboard::returnToHub);

        for (Class<? extends UIDashboardPanel> target : UICentralHubScreen.workspaces())
        {
            boolean current = this.panel != null && this.panel.getClass() == target;

            menu.action(current ? Icons.CHECKMARK : UICentralHubScreen.isDisabled(target) ? Icons.LOCKED : UICentralHubScreen.iconOf(target), UICentralHubScreen.nameOf(target), () -> this.dashboard.openHubTarget(target));
        }
    }

    private void fillToolsMenu(ContextMenuManager menu)
    {
        if (this.provider != null)
        {
            this.provider.fillToolsMenu(menu);
        }
    }

    private void fillHelpMenu(ContextMenuManager menu)
    {
        if (this.provider != null)
        {
            this.provider.fillHelpMenu(menu);
        }

        menu.action(Icons.FIVE_STAR, UIKeys.MENU_HELP_WHATS_NEW, () -> this.dashboard.openChangelog(this.getContext()));
        menu.action(Icons.HELP, UIKeys.MENU_HELP_ABOUT, () -> this.dashboard.openAbout(this.getContext()));
    }

    @Override
    public void render(UIContext context)
    {
        this.syncMode();

        if (this.provider != null)
        {
            boolean wantTools = this.provider.hasToolsMenu();
            mchorse.bbs_mod.l10n.keys.IKey title = this.provider.getToolsMenuTitle() == null ? UIKeys.MENU_TOOLS : this.provider.getToolsMenuTitle();

            if (wantTools != this.lastTools || this.tools.label != title)
            {
                this.tools.label = title;
                this.applyVisibility();
                this.layoutItems();
                this.resize();
            }
        }

        if (this.borrowed != null && this.borrowed.getContentWidth() != this.borrowed.area.w)
        {
            this.resize();
        }

        if (this.classicMode)
        {
            ClassicTheme.header(context.batcher, this.area, this.area.h);
        }
        else
        {
            context.batcher.box(this.area.x, this.area.y, this.area.ex(), this.area.ey(), BBSSettings.chromeSurface());
            context.batcher.box(this.area.x, this.area.ey() - 1, this.area.ex(), this.area.ey(), BBSSettings.dividerColor());

            BrandLogo.render(context, this.area.x + LEFT_MARGIN, this.area.y + (this.area.h - LOGO_SIZE) / 2, LOGO_SIZE);
        }

        super.render(context);

        String badge = this.provider == null ? null : this.provider.getMenuBadge();

        if (badge != null)
        {
            int w = context.batcher.getFont().getWidth(badge) + 8;
            int right = this.borrowed != null ? this.borrowed.area.x : this.area.ex() - this.endWidth();
            int x = right - w - 6;

            context.batcher.box(x, this.area.y + 2, x + w, this.area.ey() - 3, 0xCC8B1A1A);
            context.batcher.textShadow(badge, x + 4, this.area.my(context.batcher.getFont().getHeight()), Colors.WHITE);
        }
    }
}
