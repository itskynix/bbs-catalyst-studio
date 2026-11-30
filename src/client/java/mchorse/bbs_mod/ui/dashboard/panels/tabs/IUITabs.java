package mchorse.bbs_mod.ui.dashboard.panels.tabs;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;

public interface IUITabs
{
    boolean areTabsEnabled();

    int getTabCount();

    int getCurrentTab();

    IKey getTabLabel(int index);

    IKey getTabTooltip(int index);

    Icon getTabIcon(int index);

    IKey getNewTabLabel();

    boolean isNewTab(int index);

    boolean canCloseTab(int index);

    void addTab();

    void switchTab(int index);

    void closeTab(int index);

    void closeOtherTabs(int index);

    void closeTabsLeft(int index);

    void closeTabsRight(int index);
}
