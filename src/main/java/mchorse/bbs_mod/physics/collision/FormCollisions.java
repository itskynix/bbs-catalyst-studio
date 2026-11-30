package mchorse.bbs_mod.physics.collision;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.forms.ValueData;
import mchorse.bbs_mod.physics.forms.IPhysicsForm;

public final class FormCollisions
{
    public static final String KEY = "bbs_physics:collision";

    private FormCollisions()
    {}

    public static FormCollision get(Form form)
    {
        ValueData value = value(form);

        return value == null ? FormCollision.EMPTY : CollisionIO.fromData(value.get());
    }

    public static void set(Form form, FormCollision collision)
    {
        ValueData value = value(form);

        if (value == null)
        {
            return;
        }

        MapType map = CollisionIO.toData(collision);

        value.set(map.isEmpty() ? null : map);
    }

    public static boolean has(Form form)
    {
        ValueData value = value(form);

        return value != null && value.get() instanceof MapType map && !map.isEmpty();
    }

    private static ValueData value(Form form)
    {
        return form instanceof IPhysicsForm holder ? holder.bbs_physics$getCollision() : null;
    }
}
