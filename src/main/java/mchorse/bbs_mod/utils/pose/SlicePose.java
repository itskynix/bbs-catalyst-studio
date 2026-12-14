package mchorse.bbs_mod.utils.pose;

import mchorse.bbs_mod.data.types.MapType;

public class SlicePose extends Transform
{
    public boolean enabled;
    public boolean invert;
    public final BoneMask bones = new BoneMask();

    public static SlicePose of(Transform transform)
    {
        SlicePose pose = new SlicePose();

        if (transform != null)
        {
            pose.copy(transform);
        }

        return pose;
    }

    @Override
    public SlicePose copy()
    {
        SlicePose pose = new SlicePose();

        pose.copy(this);

        return pose;
    }

    @Override
    public void copy(Transform transform)
    {
        super.copy(transform);

        if (transform instanceof SlicePose pose)
        {
            this.copyFlags(pose);
        }
    }

    public void copyFlags(SlicePose pose)
    {
        this.enabled = pose.enabled;
        this.invert = pose.invert;
        this.bones.copy(pose.bones);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (!(obj instanceof SlicePose pose))
        {
            return false;
        }

        return this.enabled == pose.enabled && this.invert == pose.invert && this.bones.equals(pose.bones) && super.equals(obj);
    }

    @Override
    public int contentHash()
    {
        int hash = super.contentHash();

        hash = 31 * hash + (this.enabled ? 1 : 0);
        hash = 31 * hash + (this.invert ? 1 : 0);
        hash = 31 * hash + this.bones.contentHash();

        return hash;
    }

    @Override
    public boolean isDefault()
    {
        return !this.enabled && !this.invert && this.bones.isDefault() && super.equals(Transform.DEFAULT);
    }

    @Override
    public void toData(MapType data)
    {
        super.toData(data);

        if (this.enabled)
        {
            data.putBool("on", true);
        }

        if (this.invert)
        {
            data.putBool("inv", true);
        }

        if (!this.bones.isDefault())
        {
            data.put("bones", this.bones.toData());
        }
    }

    @Override
    public void fromData(MapType data)
    {
        super.fromData(data);

        this.enabled = data.getBool("on", false);
        this.invert = data.getBool("inv", false);
        this.bones.fromData(data.getMap("bones"));
    }
}
