package mchorse.bbs_mod.physics.chain;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.forms.ValueData;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.forms.PhysicsType;
import mchorse.bbs_mod.physics.forms.IModelPhysicsForm;
import mchorse.bbs_mod.physics.forms.PhysicsKnobValue;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;

public final class FormChains
{
    public static final String KEY = "bbs_physics:chain";

    private FormChains()
    {}

    public static FormChain get(Form form)
    {
        ValueData value = value(form);

        if (value == null || !(form instanceof IModelPhysicsForm model))
        {
            return FormChain.EMPTY;
        }

        FormChain chain = ChainIO.fromData(value.get());

        if (ChainIO.hasKnobs(value.get()))
        {
            for (ChainKnob knob : ChainKnob.values())
            {
                model.bbs_physics$getChainKnob(knob).set(knob.of(chain));
            }

            MapType stripped = ChainIO.toData(chain, false);

            value.set(stripped.isEmpty() ? null : stripped);

            return chain.withEnabled(isEnabled(form));
        }

        for (ChainKnob knob : ChainKnob.values())
        {
            chain = knob.into(chain, model.bbs_physics$getChainKnob(knob).get());
        }

        return chain.withEnabled(isEnabled(form));
    }

    public static void set(Form form, FormChain chain)
    {
        ValueData value = value(form);

        if (value == null || !(form instanceof IModelPhysicsForm model))
        {
            return;
        }

        for (ChainKnob knob : ChainKnob.values())
        {
            PhysicsKnobValue stored = model.bbs_physics$getChainKnob(knob);
            float wanted = knob.of(chain);

            if (stored.getOriginalValue() != wanted)
            {
                stored.set(wanted);
            }
        }

        MapType map = ChainIO.toData(chain, false);

        value.set(map.isEmpty() ? null : map);
    }

    public static boolean isEnabled(Form form)
    {
        return PhysicsForms.getType(form) == PhysicsType.CHAIN;
    }

    public static RagdollState getState(Form form)
    {
        return form instanceof IModelPhysicsForm chain ? chain.bbs_physics$getChainState() : null;
    }

    public static void setState(Form form, RagdollState state)
    {
        if (form instanceof IModelPhysicsForm chain)
        {
            chain.bbs_physics$setChainState(state);
        }
    }

    private static ValueData value(Form form)
    {
        return form instanceof IModelPhysicsForm holder ? holder.bbs_physics$getChain() : null;
    }
}
