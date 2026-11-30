package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

import java.util.function.Predicate;

public class PhysicsKnobValue extends ValueFloat
{
    private final float fallback;
    private final Predicate<Form> shown;

    public PhysicsKnobValue(String id, float fallback, float min, float max, Predicate<Form> shown)
    {
        super(id, fallback, min, max);

        this.fallback = fallback;
        this.shown = shown;

        this.slider();
    }

    public float getFallback()
    {
        return this.fallback;
    }

    @Override
    public boolean isVisible()
    {
        return super.isVisible() && this.getParent() instanceof Form form && this.shown.test(form);
    }

    public boolean isWorthStoring()
    {
        return this.isVisible() || this.getOriginalValue() != this.fallback;
    }
}
