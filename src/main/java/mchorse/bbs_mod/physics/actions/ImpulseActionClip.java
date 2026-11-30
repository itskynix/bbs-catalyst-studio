package mchorse.bbs_mod.physics.actions;

import mchorse.bbs_mod.actions.ActionRelocation;
import mchorse.bbs_mod.actions.types.ActionClip;
import net.minecraft.util.math.Vec3d;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.camera.values.ValuePoint;
import mchorse.bbs_mod.settings.values.numeric.ValueBoolean;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.clips.Clip;

public class ImpulseActionClip extends ActionClip
{
    public final ValueBoolean onlyThisReplay = new ValueBoolean("onlyThisReplay", false);

    public final ValuePoint point = new ValuePoint("point", new Point(0D, 0D, 0D));

    public final ValueBoolean radial = new ValueBoolean("radial", true);

    public final ValueFloat strength = new ValueFloat("strength", 10F);

    public final ValueFloat radius = new ValueFloat("radius", 3F);

    public final ValuePoint direction = new ValuePoint("direction", new Point(0D, 1D, 0D));

    public ImpulseActionClip()
    {
        super();

        this.add(this.point);
        this.add(this.onlyThisReplay);
        this.add(this.radial);
        this.add(this.strength);
        this.add(this.radius);
        this.add(this.direction);
    }

    @Override
    public void relocate(ActionRelocation relocation)
    {
        Point at = this.point.get();
        Vec3d moved = relocation.point(at.x, at.y, at.z);

        this.point.set(new Point(moved.x, moved.y, moved.z));

        Point way = this.direction.get();
        Vec3d turned = relocation.vector(way.x, way.y, way.z);

        this.direction.set(new Point(turned.x, turned.y, turned.z));
    }

    @Override
    protected Clip create()
    {
        return new ImpulseActionClip();
    }
}
