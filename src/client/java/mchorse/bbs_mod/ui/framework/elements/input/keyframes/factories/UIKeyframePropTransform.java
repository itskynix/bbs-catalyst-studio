package mchorse.bbs_mod.ui.framework.elements.input.keyframes.factories;

import mchorse.bbs_mod.ui.framework.elements.input.UIDeltaPropTransform;
import mchorse.bbs_mod.ui.framework.elements.input.keyframes.UIKeyframes;
import mchorse.bbs_mod.utils.pose.Transform;

public abstract class UIKeyframePropTransform extends UIDeltaPropTransform
{
    protected abstract UIKeyframes getKeyframes();

    protected Transform getAutoKeyTransform(float tick)
    {
        return null;
    }

    @Override
    protected Transform getTargetTransform()
    {
        UIKeyframes keyframes = this.getKeyframes();
        Float tick = keyframes == null ? null : keyframes.getAutoKeyframeTick();

        if (tick != null)
        {
            Transform transform = this.getAutoKeyTransform(tick);

            if (transform != null)
            {
                return transform;
            }
        }

        return this.getTransform();
    }
}
