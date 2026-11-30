package mchorse.bbs_mod.physics.actions;

import mchorse.bbs_mod.actions.ActionRelocation;
import mchorse.bbs_mod.actions.types.ActionClip;
import net.minecraft.util.math.Vec3d;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.settings.values.core.ValueString;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;

public class TearActionClip extends ActionClip
{
    public final ValueString bone = new ValueString("bone", "");

    public final ValueFloat strength = new ValueFloat("strength", 5F);

    public final ValuePoint direction = new ValuePoint("direction", new Point(0D, 1D, 0D));

    public TearActionClip()
    {
        super();

        this.add(this.bone);
        this.add(this.strength);
        this.add(this.direction);
    }

    @Override
    public void relocate(ActionRelocation relocation)
    {
        Point way = this.direction.get();
        Vec3d turned = relocation.vector(way.x, way.y, way.z);

        this.direction.set(new Point(turned.x, turned.y, turned.z));
    }

    @Override
    protected Clip create()
    {
        return new TearActionClip();
    }
}
