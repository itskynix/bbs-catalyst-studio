package mchorse.bbs_mod.ui.utils.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;

public class MenuIcon
{
    public final Icon icon;
    public final MenuVerb.Slot slot;
    public final Runnable runnable;

    public IKey label;
    public boolean enabled = true;

    public boolean keepOpen;

    public MenuIcon(MenuVerb verb, Runnable runnable)
    {
        this(verb.icon, verb.label, verb.slot, runnable);
    }

    public MenuIcon(Icon icon, IKey label, MenuVerb.Slot slot, Runnable runnable)
    {
        this.icon = icon;
        this.label = label;
        this.slot = slot;
        this.runnable = runnable;
    }

    public MenuIcon label(IKey label)
    {
        this.label = label;

        return this;
    }

    public MenuIcon enabled(boolean enabled)
    {
        this.enabled = enabled;

        return this;
    }

    public MenuIcon keepOpen()
    {
        this.keepOpen = true;

        return this;
    }
}
