package mchorse.bbs_mod.film.replays.tracks;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.settings.values.base.BaseValueBasic;
import mchorse.bbs_mod.ui.utils.icons.Icon;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;

import java.util.function.Supplier;

public record TrackDescriptor(
    TrackId id,
    KeyframeChannel channel,
    Form owner,
    IKey title,
    Icon icon,
    int color,
    BaseValueBasic property,
    Supplier<Object> seed,
    TrackId parent
)
{
    public TrackDescriptor(TrackId id, KeyframeChannel channel, Form owner, IKey title, Icon icon, int color, BaseValueBasic property)
    {
        this(id, channel, owner, title, icon, color, property, null, null);
    }

    public TrackDescriptor seed(Supplier<Object> seed)
    {
        return new TrackDescriptor(this.id, this.channel, this.owner, this.title, this.icon, this.color, this.property, seed, this.parent);
    }

    public TrackDescriptor under(TrackId parent)
    {
        return new TrackDescriptor(this.id, this.channel, this.owner, this.title, this.icon, this.color, this.property, this.seed, parent);
    }

    public String filterKey()
    {
        return this.kind() == TrackKind.BONE ? this.title.get() : StringUtils.fileName(this.key());
    }

    public TrackKind kind()
    {
        return this.id.kind();
    }

    public String key()
    {
        return this.id.toKey();
    }
}
