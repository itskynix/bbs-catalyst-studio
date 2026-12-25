package mchorse.bbs_mod.camera.export;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.ui.utils.icons.Icons;

import java.util.Locale;

public enum ExportPresetGroup
{
    YOUTUBE(Icons.YOUTUBE, 0xe04343),
    SOCIAL(Icons.TIKTOK, 0xd158b8),
    AUDIO(Icons.SOUND, 0x5fbf55),
    CINEMA(Icons.FILM, 0xe0a03a),
    EDITING(Icons.EDIT, 0x4f8fe0),
    SMALL(Icons.DISCORD, 0x7a7de8),
    PREVIEW(Icons.STOPWATCH, 0x46b8a8),
    FRAMES(Icons.GALLERY, 0xb9b04a);

    private final Icon icon;
    private final int color;

    ExportPresetGroup(Icon icon, int color)
    {
        this.icon = icon;
        this.color = color;
    }

    public Icon getIcon()
    {
        return this.icon;
    }

    public int getColor()
    {
        return this.color;
    }

    public IKey getLabel()
    {
        return L10n.lang("bbs.ui.deliver.presets.group." + this.name().toLowerCase(Locale.ROOT));
    }
}
