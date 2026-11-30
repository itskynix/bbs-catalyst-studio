package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;

public class PhysicsAuthorityValue extends ValueFloat
{
    public PhysicsAuthorityValue(String id)
    {
        super(id, 1F, 0F, 1F);
    }

    @Override
    public boolean isVisible()
    {
        return super.isVisible() && this.getParent() instanceof Form form && PhysicsForms.isSimulated(form)
            && PhysicsForms.getType(form) != PhysicsType.DESTRUCTION;
    }
}
