package mchorse.bbs_mod.ui.dashboard.panels.tabs;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;

public interface IUITabsHost
{
    void openTab(String id);

    String getOpenId();

    default void saveOpen()
    {}

    IKey getNewTabLabel();

    Icon getTabIcon(String id);

    default IKey getTabLabel(String id)
    {
        return IKey.raw(id);
    }

    default IKey getTabTooltip(String id)
    {
        return null;
    }
}
