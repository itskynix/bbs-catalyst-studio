package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.forms.forms.utils.Anchor;

public final class PhysicsAnchor
{
    private PhysicsAnchor() {}

    public static Anchor release(Anchor anchor, float authority)
    {
        return anchor.isFadeOut() && authority > 0F && authority < 1F ? anchor.previous.copy() : anchor;
    }
}
