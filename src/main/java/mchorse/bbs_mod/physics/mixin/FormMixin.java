package mchorse.bbs_mod.physics.mixin;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.physics.forms.ValueData;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.physics.collision.FormCollisions;
import mchorse.bbs_mod.physics.forms.BodyKnob;
import mchorse.bbs_mod.physics.forms.IPhysicsForm;
import mchorse.bbs_mod.physics.forms.PhysicsKnobValue;
import mchorse.bbs_mod.physics.forms.PhysicsAuthorityValue;
import mchorse.bbs_mod.physics.forms.PhysicsBodyState;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Form.class)
public class FormMixin implements IPhysicsForm
{
    @Unique
    private ValueData bbs_physics$collision;

    @Unique
    private ValueData bbs_physics$body;

    @Unique
    private ValueFloat bbs_physics$authority;

    @Unique
    private PhysicsBodyState bbs_physics$bodyState;

    @Unique
    private PhysicsKnobValue[] bbs_physics$bodyKnobs;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void bbs_physics$addPhysics(CallbackInfo info)
    {
        ValueData collision = new ValueData(FormCollisions.KEY);
        ValueData body = new ValueData(PhysicsForms.BODY_KEY);

        collision.invisible();
        body.invisible();

        ValueFloat authority = new PhysicsAuthorityValue(PhysicsForms.AUTHORITY_KEY);

        authority.slider();

        this.bbs_physics$collision = collision;
        this.bbs_physics$body = body;
        this.bbs_physics$authority = authority;

        Form form = (Form) (Object) this;

        form.add(collision);
        form.add(body);
        form.add(authority);

        BodyKnob[] knobs = BodyKnob.values();

        this.bbs_physics$bodyKnobs = new PhysicsKnobValue[knobs.length];

        for (BodyKnob knob : knobs)
        {
            PhysicsKnobValue value = new PhysicsKnobValue(knob.id, knob.fallback, knob.min, knob.max, PhysicsForms::isBody);

            this.bbs_physics$bodyKnobs[knob.ordinal()] = value;
            form.add(value);
        }
    }

    protected boolean canPersist(BaseValue value)
    {
        return !(value instanceof PhysicsKnobValue knob) || knob.isWorthStoring();
    }

    @Override
    public PhysicsKnobValue bbs_physics$getBodyKnob(BodyKnob knob)
    {
        return this.bbs_physics$bodyKnobs[knob.ordinal()];
    }

    @Override
    public ValueData bbs_physics$getCollision()
    {
        return this.bbs_physics$collision;
    }

    @Override
    public ValueData bbs_physics$getBody()
    {
        return this.bbs_physics$body;
    }

    @Override
    public ValueFloat bbs_physics$getAuthority()
    {
        return this.bbs_physics$authority;
    }

    @Override
    public PhysicsBodyState bbs_physics$getBodyState()
    {
        return this.bbs_physics$bodyState;
    }

    @Override
    public void bbs_physics$setBodyState(PhysicsBodyState state)
    {
        this.bbs_physics$bodyState = state;
    }
}
