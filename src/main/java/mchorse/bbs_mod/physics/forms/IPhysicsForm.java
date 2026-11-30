package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public interface IPhysicsForm
{
    ValueData bbs_physics$getCollision();

    ValueData bbs_physics$getBody();

    ValueFloat bbs_physics$getAuthority();

    PhysicsKnobValue bbs_physics$getBodyKnob(BodyKnob knob);

    PhysicsBodyState bbs_physics$getBodyState();

    void bbs_physics$setBodyState(PhysicsBodyState state);
}
