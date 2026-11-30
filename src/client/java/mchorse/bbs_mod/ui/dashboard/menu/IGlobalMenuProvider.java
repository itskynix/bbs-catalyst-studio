package mchorse.bbs_mod.ui.dashboard.menu;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.dashboard.panels.bar.UIPanelActionBar;
import mchorse.bbs_mod.ui.utils.context.ContextMenuManager;

public interface IGlobalMenuProvider
{
    default void fillFileMenu(ContextMenuManager menu)
    {}

    default boolean hasEditMenu()
    {
        return false;
    }

    default void fillEditMenu(ContextMenuManager menu)
    {}

    default boolean hasWindowMenu()
    {
        return false;
    }

    default void fillWindowMenu(ContextMenuManager menu)
    {}

    default boolean hasToolsMenu()
    {
        return false;
    }

    default void fillToolsMenu(ContextMenuManager menu)
    {}

    default IKey getToolsMenuTitle()
    {
        return null;
    }

    default void fillHelpMenu(ContextMenuManager menu)
    {}

    default UIPanelActionBar getQuickActions()
    {
        return null;
    }

    default String getMenuBadge()
    {
        return null;
    }
}
