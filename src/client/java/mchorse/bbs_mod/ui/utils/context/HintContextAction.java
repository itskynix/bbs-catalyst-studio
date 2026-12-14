package mchorse.bbs_mod.ui.utils.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;

public class HintContextAction extends ContextAction
{
    private final IKey hint;

    public HintContextAction(Icon icon, IKey label, IKey hint, Runnable runnable)
    {
        super(icon, label, runnable);

        this.hint = hint;
    }

    @Override
    public String getShortcut()
    {
        return this.hint.get();
    }
}
