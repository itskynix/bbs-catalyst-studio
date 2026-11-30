package mchorse.bbs_mod.physics.ragdoll;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.forms.ValueData;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.forms.PhysicsType;
import mchorse.bbs_mod.physics.forms.IModelPhysicsForm;
import mchorse.bbs_mod.physics.forms.PhysicsKnobValue;

public final class FormRagdolls
{
    public static final String KEY = "bbs_physics:ragdoll";

    private FormRagdolls()
    {}

    public static FormRagdoll get(Form form)
    {
        ValueData value = value(form);

        if (value == null || !(form instanceof IModelPhysicsForm model))
        {
            return FormRagdoll.EMPTY;
        }

        FormRagdoll ragdoll = RagdollIO.fromData(value.get());

        if (RagdollIO.hasKnobs(value.get()))
        {
            for (RagdollKnob knob : RagdollKnob.values())
            {
                model.bbs_physics$getRagdollKnob(knob).set(knob.of(ragdoll));
            }

            MapType stripped = RagdollIO.toData(ragdoll, false);

            value.set(stripped.isEmpty() ? null : stripped);

            return ragdoll.withEnabled(isEnabled(form));
        }

        for (RagdollKnob knob : RagdollKnob.values())
        {
            ragdoll = knob.into(ragdoll, model.bbs_physics$getRagdollKnob(knob).get());
        }

        return ragdoll.withEnabled(isEnabled(form));
    }

    public static void set(Form form, FormRagdoll ragdoll)
    {
        ValueData value = value(form);

        if (value == null || !(form instanceof IModelPhysicsForm model))
        {
            return;
        }

        for (RagdollKnob knob : RagdollKnob.values())
        {
            PhysicsKnobValue stored = model.bbs_physics$getRagdollKnob(knob);
            float wanted = knob.of(ragdoll);

            if (stored.getOriginalValue() != wanted)
            {
                stored.set(wanted);
            }
        }

        MapType map = RagdollIO.toData(ragdoll, false);

        value.set(map.isEmpty() ? null : map);
    }

    public static boolean isEnabled(Form form)
    {
        return PhysicsForms.getType(form) == PhysicsType.RAGDOLL;
    }

    public static RagdollState getState(Form form)
    {
        return form instanceof IModelPhysicsForm ragdoll ? ragdoll.bbs_physics$getRagdollState() : null;
    }

    public static void setState(Form form, RagdollState state)
    {
        if (form instanceof IModelPhysicsForm ragdoll)
        {
            ragdoll.bbs_physics$setRagdollState(state);
        }
    }

    private static ValueData value(Form form)
    {
        return form instanceof IModelPhysicsForm holder ? holder.bbs_physics$getRagdoll() : null;
    }
}
