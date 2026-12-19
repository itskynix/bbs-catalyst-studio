package mchorse.bbs_mod.ui.dashboard.panels.tabs;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.dashboard.UIDashboard;
import mchorse.bbs_mod.ui.dashboard.panels.UICentralHubPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.UIEditorDashboardPanel;
import mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen;
import mchorse.bbs_mod.ui.framework.elements.windows.ClassicTheme;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.ArrayList;
import java.util.List;

public class UIGlobalTabs implements IUITabs
{
    private static class Entry
    {
        public UIDashboardPanel panel;
        public DataTab tab;

        public Entry(UIDashboardPanel panel, DataTab tab)
        {
            this.panel = panel;
            this.tab = tab;
        }

        public boolean isHub()
        {
            return this.panel == null;
        }
    }

    public static final IKey CENTRAL_HUB = UIKeys.CENTRAL_HUB_TAB;

    private final UIDashboard dashboard;
    private final List<Entry> entries = new ArrayList<>();

    private UIDataTabs bar;
    private int current;

    private boolean busy;

    public UIGlobalTabs(UIDashboard dashboard)
    {
        this.dashboard = dashboard;

        this.entries.add(new Entry(null, null));
    }

    public void setBar(UIDataTabs bar)
    {
        this.bar = bar;

        this.sync();
    }

    public void sync()
    {
        if (!this.busy)
        {
            this.reconcile();
        }

        if (this.bar != null)
        {
            this.bar.sync();

            if (ClassicTheme.on())
            {
                this.bar.setVisible(false);
            }
        }
    }

    public void onPanelChanged()
    {
        this.sync();
    }

    private void reconcile()
    {
        this.entries.removeIf((entry) -> entry.tab != null && entry.panel instanceof UIEditorDashboardPanel editor && !editor.tabs.contains(entry.tab));

        UIDashboardPanel panel = this.dashboard.getPanels().panel;

        if (panel instanceof UIEditorDashboardPanel editor && UICentralHubScreen.isWorkspace(editor.getClass()))
        {
            for (DataTab tab : editor.tabs)
            {
                if (tab == editor.tabs.getCurrent() || tab.dataId != null)
                {
                    this.adopt(editor, tab);
                }
            }
        }
        else if (panel instanceof UICentralHubPanel)
        {
            if (this.findHub() < 0)
            {
                this.entries.add(new Entry(null, null));
            }
        }
        else if (panel != null && UICentralHubScreen.isWorkspace(panel.getClass()) && !(panel instanceof UIEditorDashboardPanel))
        {
            if (this.indexOf(panel, null) < 0)
            {
                this.entries.add(new Entry(panel, null));
            }
        }

        this.current = Math.max(0, Math.min(this.current, this.entries.size() - 1));
    }

    private void adopt(UIEditorDashboardPanel editor, DataTab tab)
    {
        if (this.indexOf(editor, tab) < 0)
        {
            this.entries.add(new Entry(editor, tab));
        }
    }

    private int indexOf(UIDashboardPanel panel, DataTab tab)
    {
        for (int i = 0; i < this.entries.size(); i++)
        {
            Entry entry = this.entries.get(i);

            if (entry.panel == panel && entry.tab == tab)
            {
                return i;
            }
        }

        return -1;
    }

    private int findHub()
    {
        for (int i = 0; i < this.entries.size(); i++)
        {
            if (this.entries.get(i).isHub())
            {
                return i;
            }
        }

        return -1;
    }

    private boolean isOwned(DataTab tab)
    {
        for (Entry entry : this.entries)
        {
            if (entry.tab == tab)
            {
                return true;
            }
        }

        return false;
    }

    private boolean isShown(Entry entry)
    {
        UIDashboardPanel shown = this.dashboard.getPanels().panel;

        if (entry.isHub())
        {
            return shown instanceof UICentralHubPanel;
        }

        if (entry.panel != shown)
        {
            return false;
        }

        return entry.tab == null || (entry.panel instanceof UIEditorDashboardPanel editor && editor.tabs.getCurrent() == entry.tab);
    }

    public void openCentralHubTab()
    {
        this.entries.add(new Entry(null, null));
        this.activate(this.entries.size() - 1);
    }

    public void pick(Class<? extends UIDashboardPanel> target)
    {
        UIDashboardPanel panel = this.dashboard.getPanel(target);

        if (panel == null || mchorse.bbs_mod.ui.dashboard.panels.landing.UICentralHubScreen.isLocked(target))
        {
            return;
        }

        int index = this.current >= 0 && this.current < this.entries.size() && this.entries.get(this.current).isHub() ? this.current : this.findHub();

        if (index < 0)
        {
            this.entries.add(new Entry(null, null));

            index = this.entries.size() - 1;
        }

        Entry entry = this.entries.get(index);

        entry.panel = panel;
        entry.tab = panel instanceof UIEditorDashboardPanel editor ? editor.tabs.takeEmptyTab((tab) -> !this.isOwned(tab)) : null;

        this.activate(index);

        if (entry.tab != null && entry.tab.dataId == null && panel instanceof UIEditorDashboardPanel editor)
        {
            editor.syncLanding();
        }
    }

    public void openPanel(Class<? extends UIDashboardPanel> target)
    {
        UIDashboardPanel panel = this.dashboard.getPanel(target);

        if (panel == null || UICentralHubScreen.isLocked(target))
        {
            return;
        }

        if (!UICentralHubScreen.isWorkspace(target))
        {
            this.dashboard.setPanel(panel);

            return;
        }

        for (int i = 0; i < this.entries.size(); i++)
        {
            if (this.entries.get(i).panel == panel)
            {
                this.activate(i);

                return;
            }
        }

        this.pick(target);
    }

    private void activate(int index)
    {
        Entry entry = this.entries.get(index);

        this.busy = true;

        try
        {
            UIDashboardPanel target = entry.isHub() ? this.dashboard.getPanel(UICentralHubPanel.class) : entry.panel;

            if (target != null && this.dashboard.getPanels().panel != target)
            {
                this.dashboard.setPanel(target);
            }

            if (entry.tab != null && entry.panel instanceof UIEditorDashboardPanel editor)
            {
                editor.tabs.switchTab(entry.tab);
            }

            this.current = index;
        }
        finally
        {
            this.busy = false;
        }

        this.sync();
    }

    private void remove(Entry entry)
    {
        this.entries.remove(entry);

        if (entry.tab != null && entry.panel instanceof UIEditorDashboardPanel editor)
        {
            editor.tabs.closeTab(entry.tab);
        }
    }

    private void afterRemoval(int preferred)
    {
        if (this.entries.isEmpty())
        {
            this.entries.add(new Entry(null, null));
        }

        this.activate(Math.max(0, Math.min(preferred, this.entries.size() - 1)));
    }

    @Override
    public boolean areTabsEnabled()
    {
        return true;
    }

    @Override
    public int getTabCount()
    {
        return this.entries.size();
    }

    @Override
    public int getCurrentTab()
    {
        if (this.current >= 0 && this.current < this.entries.size() && this.isShown(this.entries.get(this.current)))
        {
            return this.current;
        }

        for (int i = 0; i < this.entries.size(); i++)
        {
            if (this.isShown(this.entries.get(i)))
            {
                return i;
            }
        }

        return -1;
    }

    @Override
    public IKey getTabLabel(int index)
    {
        Entry entry = this.entries.get(index);

        if (entry.isHub())
        {
            return CENTRAL_HUB;
        }

        if (entry.panel instanceof UIEditorDashboardPanel editor && entry.tab != null)
        {
            return entry.tab.dataId == null ? editor.getNewTabLabel() : editor.getTabLabel(entry.tab.dataId);
        }

        return IKey.constant(UIKeys.CENTRAL_HUB_TAB_SUFFIX.get().replace("%s", UICentralHubScreen.nameOf(entry.panel.getClass()).get()));
    }

    @Override
    public IKey getTabTooltip(int index)
    {
        Entry entry = this.entries.get(index);

        if (entry.panel instanceof UIEditorDashboardPanel editor && entry.tab != null)
        {
            return editor.getTabTooltip(entry.tab.dataId);
        }

        return null;
    }

    @Override
    public Icon getTabIcon(int index)
    {
        Entry entry = this.entries.get(index);

        if (entry.isHub())
        {
            return Icons.LAYOUT;
        }

        if (entry.panel instanceof UIEditorDashboardPanel editor && entry.tab != null && entry.tab.dataId != null)
        {
            return editor.getTabIcon(entry.tab.dataId);
        }

        return UICentralHubScreen.iconOf(entry.panel.getClass());
    }

    @Override
    public IKey getNewTabLabel()
    {
        return CENTRAL_HUB;
    }

    @Override
    public boolean isNewTab(int index)
    {
        return false;
    }

    @Override
    public boolean canCloseTab(int index)
    {
        return index >= 0 && index < this.entries.size();
    }

    @Override
    public void addTab()
    {
        this.openCentralHubTab();
    }

    @Override
    public void switchTab(int index)
    {
        if (index >= 0 && index < this.entries.size())
        {
            this.activate(index);
        }
    }

    @Override
    public void closeTab(int index)
    {
        if (index < 0 || index >= this.entries.size())
        {
            return;
        }

        this.busy = true;

        try
        {
            this.remove(this.entries.get(index));
        }
        finally
        {
            this.busy = false;
        }

        this.afterRemoval(index > 0 ? index - 1 : 0);
    }

    @Override
    public void closeOtherTabs(int index)
    {
        this.closeWhere(index, (i) -> i != index);
    }

    @Override
    public void closeTabsLeft(int index)
    {
        this.closeWhere(index, (i) -> i < index);
    }

    @Override
    public void closeTabsRight(int index)
    {
        this.closeWhere(index, (i) -> i > index);
    }

    private void closeWhere(int keep, java.util.function.IntPredicate close)
    {
        if (keep < 0 || keep >= this.entries.size())
        {
            return;
        }

        Entry kept = this.entries.get(keep);
        List<Entry> doomed = new ArrayList<>();

        for (int i = 0; i < this.entries.size(); i++)
        {
            if (close.test(i))
            {
                doomed.add(this.entries.get(i));
            }
        }

        this.busy = true;

        try
        {
            for (Entry entry : doomed)
            {
                this.remove(entry);
            }
        }
        finally
        {
            this.busy = false;
        }

        this.afterRemoval(this.entries.indexOf(kept));
    }
}
