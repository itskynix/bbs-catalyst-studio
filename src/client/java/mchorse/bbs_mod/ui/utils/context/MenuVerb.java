package mchorse.bbs_mod.ui.utils.context;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public enum MenuVerb
{
    BACK(Icons.ARROW_LEFT, UIKeys.GENERAL_BACK, Slot.NAVIGATE),
    ADD(Icons.ADD, UIKeys.GENERAL_ADD, Slot.CREATE),
    REMOVE(Icons.REMOVE, UIKeys.GENERAL_REMOVE, Slot.DESTROY),
    COPY(Icons.COPY, UIKeys.GENERAL_COPY, Slot.CLIPBOARD),
    PASTE(Icons.PASTE, UIKeys.GENERAL_PASTE, Slot.CLIPBOARD),
    RESET(Icons.REFRESH, UIKeys.GENERAL_RESET, Slot.DESTROY),
    SAVE(Icons.SAVED, UIKeys.GENERAL_SAVE, Slot.COMMON),
    PRESETS(Icons.MORE, UIKeys.GENERAL_PRESETS, Slot.COMMON);

    public enum Slot
    {
        NAVIGATE, CREATE, DESTROY, CLIPBOARD, COMMON;

        public boolean isDestructive()
        {
            return this == DESTROY;
        }
    }

    public final Icon icon;
    public final IKey label;
    public final Slot slot;

    MenuVerb(Icon icon, IKey label, Slot slot)
    {
        this.icon = icon;
        this.label = label;
        this.slot = slot;
    }
}
