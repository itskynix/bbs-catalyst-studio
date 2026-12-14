package mchorse.bbs_mod.utils.keyframes.factories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.utils.interps.IInterp;
import mchorse.bbs_mod.utils.interps.Interpolations;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.pose.SlicePose;

public class SlicePoseKeyframeFactory implements IKeyframeFactory<SlicePose>
{
    private final SlicePose i = new SlicePose();

    @Override
    public int contentHash(SlicePose value)
    {
        return value.contentHash();
    }

    @Override
    public SlicePose fromData(BaseType data)
    {
        SlicePose pose = new SlicePose();

        if (data != null && data.isMap())
        {
            pose.fromData(data.asMap());
        }

        return pose;
    }

    @Override
    public BaseType toData(SlicePose value)
    {
        return value.toData();
    }

    @Override
    public SlicePose createEmpty()
    {
        SlicePose pose = new SlicePose();

        pose.enabled = true;

        return pose;
    }

    @Override
    public SlicePose copy(SlicePose value)
    {
        return value.copy();
    }

    @Override
    public SlicePose interpolate(Keyframe<SlicePose> preA, Keyframe<SlicePose> a, Keyframe<SlicePose> b, Keyframe<SlicePose> postB, IInterp interpolation, float x)
    {
        if (interpolation.has(Interpolations.AUTO) || interpolation.has(Interpolations.AUTO_CLAMPED))
        {
            this.i.autoLerp(
                preA.getValue(), a.getValue(), b.getValue(), postB.getValue(),
                preA.getTick(), a.getTick(), b.getTick(), postB.getTick(),
                interpolation.has(Interpolations.AUTO_CLAMPED), x
            );
            this.i.copyFlags(a.getValue());

            return this.i;
        }

        return this.interpolate(preA.getValue(), a.getValue(), b.getValue(), postB.getValue(), interpolation, x);
    }

    @Override
    public SlicePose interpolate(SlicePose preA, SlicePose a, SlicePose b, SlicePose postB, IInterp interpolation, float x)
    {
        this.i.lerp(preA, a, b, postB, interpolation, x);
        this.i.copyFlags(a);

        return this.i;
    }
}
