package mchorse.bbs_mod.ui.framework.elements.input.drag;

import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.utils.MathUtils;

import java.util.List;

public enum TransformSpace
{
    LOCAL(true, Icons.SPACE_LOCAL, UIKeys.TRANSFORMS_SPACE_LOCAL),

    GLOBAL(true, Icons.SPACE_GLOBAL, UIKeys.TRANSFORMS_SPACE_GLOBAL),

    VIEW(true, Icons.SPACE_VIEW, UIKeys.TRANSFORMS_SPACE_VIEW),

    PARENT(true, Icons.SPACE_PARENT, UIKeys.TRANSFORMS_SPACE_PARENT),

    WORLD(true, Icons.GLOBE, UIKeys.TRANSFORMS_SPACE_WORLD);

    public final boolean implemented;

    public final Icon icon;

    public final IKey label;

    TransformSpace(boolean implemented, Icon icon, IKey label)
    {
        this.implemented = implemented;
        this.icon = icon;
        this.label = label;
    }

    public static final List<TransformSpace> DISPLAY_ORDER = List.of(PARENT, LOCAL, GLOBAL, VIEW, WORLD);

    public boolean isLocal()
    {
        return this == LOCAL;
    }

    public boolean placesOnOwnFrame()
    {
        return this == LOCAL;
    }

    public static TransformSpace load()
    {
        TransformSpace[] values = values();
        TransformSpace space = values[MathUtils.clamp(BBSSettings.transformSpace.get(), 0, values.length - 1)];

        return space.implemented ? space : PARENT;
    }

    public void remember()
    {
        BBSSettings.transformSpace.set(this.ordinal());
    }
}
