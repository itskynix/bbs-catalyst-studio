package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.physics.chain.ChainKnob;
import mchorse.bbs_mod.physics.ragdoll.RagdollKnob;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;

public interface IModelPhysicsForm
{
    ValueData bbs_physics$getRagdoll();

    RagdollState bbs_physics$getRagdollState();

    void bbs_physics$setRagdollState(RagdollState state);

    ValueData bbs_physics$getChain();

    RagdollState bbs_physics$getChainState();

    void bbs_physics$setChainState(RagdollState state);

    PhysicsKnobValue bbs_physics$getChainKnob(ChainKnob knob);

    PhysicsKnobValue bbs_physics$getRagdollKnob(RagdollKnob knob);

    PhysicsKnobValue bbs_physics$getActiveKnob(mchorse.bbs_mod.physics.ragdoll.ActiveKnob knob);
}
