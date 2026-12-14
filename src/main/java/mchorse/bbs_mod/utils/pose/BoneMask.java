package mchorse.bbs_mod.utils.pose;

import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

public class BoneMask
{
    public boolean enabled;
    public final Set<String> bones = new LinkedHashSet<>();

    public boolean affects(String bone)
    {
        return !this.enabled || (bone != null && this.bones.contains(bone));
    }

    public boolean isDefault()
    {
        return !this.enabled && this.bones.isEmpty();
    }

    public void toggle(String bone)
    {
        if (!this.bones.remove(bone))
        {
            this.bones.add(bone);
        }
    }

    public void set(Collection<String> bones)
    {
        this.bones.clear();
        this.bones.addAll(bones);
    }

    public BoneMask copy()
    {
        BoneMask mask = new BoneMask();

        mask.copy(this);

        return mask;
    }

    public void copy(BoneMask mask)
    {
        this.enabled = mask.enabled;

        if (this.bones != mask.bones)
        {
            this.set(mask.bones);
        }
    }

    public int contentHash()
    {
        return 31 * (this.enabled ? 1 : 0) + this.bones.hashCode();
    }

    @Override
    public boolean equals(Object obj)
    {
        if (!(obj instanceof BoneMask mask))
        {
            return false;
        }

        return this.enabled == mask.enabled && this.bones.equals(mask.bones);
    }

    @Override
    public int hashCode()
    {
        return this.contentHash();
    }

    public MapType toData()
    {
        MapType data = new MapType();
        ListType list = new ListType();

        for (String bone : this.bones)
        {
            list.addString(bone);
        }

        data.putBool("on", this.enabled);
        data.put("bones", list);

        return data;
    }

    public void fromData(MapType data)
    {
        this.enabled = data.getBool("on", false);
        this.bones.clear();

        ListType list = data.getList("bones");

        for (int i = 0; i < list.size(); i++)
        {
            String bone = list.getString(i, "");

            if (!bone.isEmpty())
            {
                this.bones.add(bone);
            }
        }
    }
}
