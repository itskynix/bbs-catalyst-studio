package mchorse.bbs_mod.cubic.physics;

import mchorse.bbs_mod.cubic.chains.ChainControls;

public class PhysicsControls extends ChainControls<PhysicsControl, PhysicsControls>
{
    @Override
    protected PhysicsControls createControls()
    {
        return new PhysicsControls();
    }

    @Override
    protected PhysicsControl createControl()
    {
        return new PhysicsControl();
    }

    @Override
    protected String getDataKey()
    {
        return "physics";
    }
}
