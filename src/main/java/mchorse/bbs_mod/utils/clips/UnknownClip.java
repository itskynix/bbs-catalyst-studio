package mchorse.bbs_mod.utils.clips;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.resources.Link;
import mchorse.bbs_mod.utils.factory.IUnknownType;

public class UnknownClip extends Clip implements IUnknownType
{
    private final Link type;

    private MapType raw = new MapType();

    public UnknownClip(Link type)
    {
        super();

        this.type = type;
    }

    @Override
    public Link getUnknownType()
    {
        return this.type;
    }

    @Override
    protected Clip create()
    {
        return new UnknownClip(this.type);
    }

    @Override
    public Clip copy()
    {
        UnknownClip clip = new UnknownClip(this.type);

        clip.fromData(this.raw.copy());

        return clip;
    }

    @Override
    public void fromData(BaseType data)
    {
        if (data instanceof MapType map)
        {
            this.raw = (MapType) map.copy();
        }

        super.fromData(data);
    }

    @Override
    public BaseType toData()
    {
        return this.raw.copy();
    }
}
