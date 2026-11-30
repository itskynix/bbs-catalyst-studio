package mchorse.bbs_mod.ui.dashboard.panels.landing;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.framework.UIContext;
import mchorse.bbs_mod.ui.utils.icons.Icon;

import java.io.File;

public interface ILandingHost
{
    IKey getTitle();

    Icon getTabIcon(String id);

    String getRecentType();

    void pickData(String id);

    default IKey getListLabel()
    {
        return UIKeys.PANELS_KEYS_OPEN_DATA_MANAGER;
    }

    void openDataManager();

    void requestNames();

    default IKey getCreateLabel()
    {
        return null;
    }

    default void addNewData(UIContext context)
    {}

    default File getDataFolder()
    {
        return null;
    }

    default void showInList(String id)
    {
        this.openDataManager();
    }
}
