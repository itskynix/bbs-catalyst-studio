package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.chain.ChainIO;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollIO;
import mchorse.bbs_mod.physics.structure.IStructurePhysicsForm;

public final class PhysicsForms
{
    public static final String BODY_KEY = "bbs_physics:body";

    public static final String AUTHORITY_KEY = "bbs_physics:authority";

    private PhysicsForms()
    {}

    public static PhysicsType getType(Form form)
    {
        ValueData body = bodyValue(form);

        if (body != null && BodyIO.isEnabled(body.get()))
        {
            return PhysicsType.BODY;
        }

        if (form instanceof IStructurePhysicsForm structure
            && ModifierIO.isEnabled(structure.bbs_physics$getDestruction().get()))
        {
            return PhysicsType.DESTRUCTION;
        }

        if (form instanceof IModelPhysicsForm model)
        {
            ValueData ragdoll = model.bbs_physics$getRagdoll();
            ValueData chain = model.bbs_physics$getChain();

            if (ragdoll != null && RagdollIO.isEnabled(ragdoll.get()))
            {
                return PhysicsType.RAGDOLL;
            }

            if (chain != null && ChainIO.isEnabled(chain.get()))
            {
                return PhysicsType.CHAIN;
            }
        }

        return PhysicsType.NONE;
    }

    public static void setType(Form form, PhysicsType type)
    {
        if (form == null || type == null || !(form instanceof IPhysicsForm)
            || ((type == PhysicsType.RAGDOLL || type == PhysicsType.CHAIN) && !(form instanceof IModelPhysicsForm))
            || (type == PhysicsType.DESTRUCTION && !(form instanceof IStructurePhysicsForm)))
        {
            return;
        }

        setEnabled(bodyValue(form), type == PhysicsType.BODY);

        if (form instanceof IStructurePhysicsForm structure)
        {
            setEnabled(structure.bbs_physics$getDestruction(), type == PhysicsType.DESTRUCTION);
        }

        if (form instanceof IModelPhysicsForm model)
        {
            ValueData chain = model.bbs_physics$getChain();
            boolean firstChain = chain != null && chain.get() == null;

            setEnabled(model.bbs_physics$getRagdoll(), type == PhysicsType.RAGDOLL);
            setEnabled(chain, type == PhysicsType.CHAIN);

            if (type == PhysicsType.CHAIN && firstChain && getAuthority(form) == 1F)
            {
                setAuthority(form, 0F);
            }
        }
    }

    private static void setEnabled(ValueData value, boolean enabled)
    {
        if (value == null || (!enabled && value.get() == null))
        {
            return;
        }

        MapType map = value.get() instanceof MapType stored ? (MapType) stored.copy() : new MapType();

        map.putBool(ModifierIO.KEY_ENABLED, enabled);
        value.set(map);
    }

    public static FormBody getBody(Form form)
    {
        ValueData value = bodyValue(form);

        if (value == null || !(form instanceof IPhysicsForm physics))
        {
            return FormBody.EMPTY;
        }

        FormBody body = BodyIO.fromData(value.get());

        if (BodyIO.hasKnobs(value.get()))
        {
            for (BodyKnob knob : BodyKnob.values())
            {
                physics.bbs_physics$getBodyKnob(knob).set(knob.of(body));
            }

            MapType stripped = BodyIO.toData(body, false);

            value.set(stripped.isEmpty() ? null : stripped);

            return body;
        }

        for (BodyKnob knob : BodyKnob.values())
        {
            body = knob.into(body, physics.bbs_physics$getBodyKnob(knob).get());
        }

        return body;
    }

    public static void setBody(Form form, FormBody body)
    {
        ValueData value = bodyValue(form);

        if (value == null || !(form instanceof IPhysicsForm physics))
        {
            return;
        }

        for (BodyKnob knob : BodyKnob.values())
        {
            PhysicsKnobValue stored = physics.bbs_physics$getBodyKnob(knob);
            float wanted = knob.of(body);

            if (stored.getOriginalValue() != wanted)
            {
                stored.set(wanted);
            }
        }

        MapType map = BodyIO.toData(body, false);

        value.set(map.isEmpty() ? null : map);
    }

    public static boolean isBody(Form form)
    {
        return getType(form) == PhysicsType.BODY;
    }

    public static boolean isSimulated(Form form)
    {
        return getType(form) != PhysicsType.NONE
            || form instanceof ClothForm || form instanceof BalloonForm || form instanceof ChainForm;
    }

    public static boolean isSimulatedTree(Form form)
    {
        return FormTreeWalk.any(form, PhysicsForms::isSimulated);
    }

    public static float getAuthority(Form form)
    {
        if (!(form instanceof IPhysicsForm physics))
        {
            return 1F;
        }

        ValueData body = physics.bbs_physics$getBody();

        if (isBody(form) && body != null && BodyIO.isPassive(body.get()))
        {
            return 1F;
        }

        ValueFloat authority = physics.bbs_physics$getAuthority();

        return authority == null ? 1F : MathUtils.clamp(authority.get(), 0F, 1F);
    }

    public static boolean isKinematic(Form form)
    {
        return getAuthority(form) >= 1F;
    }

    public static void setAuthority(Form form, float value)
    {
        if (form instanceof IPhysicsForm physics)
        {
            ValueFloat authority = physics.bbs_physics$getAuthority();

            if (authority != null)
            {
                authority.set(MathUtils.clamp(value, 0F, 1F));
            }
        }
    }

    public static PhysicsBodyState getState(Form form)
    {
        return form instanceof IPhysicsForm physics ? physics.bbs_physics$getBodyState() : null;
    }

    public static void setState(Form form, PhysicsBodyState state)
    {
        if (form instanceof IPhysicsForm physics)
        {
            physics.bbs_physics$setBodyState(state);
        }
    }

    private static ValueData bodyValue(Form form)
    {
        return form instanceof IPhysicsForm physics ? physics.bbs_physics$getBody() : null;
    }
}
