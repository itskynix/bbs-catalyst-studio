package mchorse.bbs_mod.ui.dashboard.panels;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.Keys;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.menu.IGlobalMenuProvider;
import mchorse.bbs_mod.ui.dashboard.panels.bar.UIPanelActionBar;
import mchorse.bbs_mod.ui.utils.UIUtils;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import mchorse.bbs_mod.ui.dashboard.panels.bar.UIPanelTopBar;
import mchorse.bbs_mod.ui.dashboard.panels.landing.ILandingHost;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UILandingScreen;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.IUITabsHost;
import mchorse.bbs_mod.ui.dashboard.panels.tabs.UITabList;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.Collection;

public abstract class UIEditorDashboardPanel extends UIDashboardPanel implements IUITabsHost, ILandingHost, IGlobalMenuProvider
{
    public final UIPanelTopBar topBar;
    public final UIElement editor;
    public final UITabList tabs;

    public UILandingScreen landing;

    protected boolean update;

    public UIEditorDashboardPanel(UIDashboard dashboard)
    {
        super(dashboard);

        this.tabs = new UITabList(this);

        this.topBar = new UIPanelTopBar();
        this.topBar.relative(this).w(1F).h(0);
        this.topBar.setVisible(false);
        this.tabs.setListener(dashboard::syncGlobalTabs);

        this.editor = new UIElement();

        this.layoutUnderTopBar(this.editor);
        this.add(this.topBar, this.editor);

        this.onOpen(() -> this.update = true);
        this.onAppear(this::requestNamesWhenStale);
    }

    private void requestNamesWhenStale()
    {
        if (this.update || (this.landing != null && this.landing.isVisible()))
        {
            this.update = false;

            this.requestNames();
        }
    }

    public UIPanelActionBar actions()
    {
        return this.topBar.actions;
    }

    @Override
    public UIPanelActionBar getQuickActions()
    {
        return this.topBar.actions;
    }

    @Override
    public void fillFileMenu(ContextMenuManager menu)
    {
        IKey create = this.getCreateLabel();

        if (create != null)
        {
            menu.action(Icons.ADD, create, () -> this.addNewData(this.getContext()));
        }

        if (this.saveInMenu())
        {
            menu.action(Icons.SAVED, UIKeys.GENERAL_SAVE, this::saveOpen).key(GLFW.GLFW_KEY_S, GLFW.GLFW_KEY_LEFT_CONTROL);
        }

        menu.action(Icons.MORE, this.getListLabel(), this::openDataManager);

        File folder = this.getDataFolder();

        if (folder != null)
        {
            menu.action(Icons.FOLDER, UIKeys.MENU_FILE_OPEN_FOLDER, () -> UIUtils.openFolder(folder));
        }
    }

    protected boolean saveInMenu()
    {
        return false;
    }

    @Override
    public boolean hasEditMenu()
    {
        return this.canMenuUndo();
    }

    @Override
    public void fillEditMenu(ContextMenuManager menu)
    {
        if (this.canMenuUndo())
        {
            menu.action(Icons.UNDO, UIKeys.MENU_EDIT_UNDO, this::menuUndo).key(GLFW.GLFW_KEY_Z, GLFW.GLFW_KEY_LEFT_CONTROL);
            menu.action(Icons.REDO, UIKeys.MENU_EDIT_REDO, this::menuRedo).key(GLFW.GLFW_KEY_Y, GLFW.GLFW_KEY_LEFT_CONTROL);
        }
    }

    protected boolean canMenuUndo()
    {
        return false;
    }

    protected void menuUndo()
    {}

    protected void menuRedo()
    {}

    protected <T extends UIElement> T layoutUnderTopBar(T element)
    {
        element.relative(this).y(0).w(1F).h(1F);

        return element;
    }

    protected void mountLanding()
    {
        this.landing = new UILandingScreen(this);

        this.add(this.layoutUnderTopBar(this.landing));

        this.syncLanding();
    }

    public void syncLanding()
    {
        if (this.landing != null)
        {
            this.landing.setVisible(this.tabs.getCurrentId() == null);
        }
    }

    @Override
    public final void openTab(String id)
    {
        this.showTab(id);
        this.syncLanding();
    }

    protected abstract void showTab(String id);

    @Override
    public IKey getNewTabLabel()
    {
        return IKey.raw(this.getHubName());
    }

    public String getHubName()
    {
        return this.getTitle().get() + " Hub";
    }

    @Override
    public Icon getTabIcon(String id)
    {
        return id == null ? Icons.SEARCH : Icons.FOLDER;
    }

    @Override
    public void pickData(String id)
    {
        this.tabs.pick(id);
    }

    @Override
    public abstract void requestNames();

    public void fillNames(Collection<String> names)
    {
        if (this.landing != null)
        {
            this.landing.fillNames(names);
        }
    }
}
