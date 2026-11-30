package mchorse.bbs_mod.physics.forms;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

public final class BodyIO
{
    private static final String KEY_PASSIVE = "passive";
    private static final String KEY_MASS = "mass";
    private static final String KEY_FRICTION = "friction";
    private static final String KEY_RESTITUTION = "restitution";
    private static final String KEY_LINEAR_DAMPING = "linear_damping";
    private static final String KEY_ANGULAR_DAMPING = "angular_damping";
    private static final String KEY_GRAVITY = "gravity";
    private static final String KEY_ASLEEP = "asleep";
    private static final String KEY_LOCK_MOVE = "lock_move";
    private static final String KEY_LOCK_SPIN = "lock_spin";

    private BodyIO()
    {}

    public static FormBody fromData(BaseType data)
    {
        if (!(data instanceof MapType map) || map.isEmpty())
        {
            return FormBody.EMPTY;
        }

        return new FormBody(
            ModifierIO.isEnabled(map),
            map.getBool(KEY_PASSIVE),
            map.getFloat(KEY_MASS, FormBody.DEFAULT_MASS),
            map.getFloat(KEY_FRICTION, FormBody.DEFAULT_FRICTION),
            map.getFloat(KEY_RESTITUTION, FormBody.DEFAULT_RESTITUTION),
            map.getFloat(KEY_LINEAR_DAMPING, FormBody.DEFAULT_LINEAR_DAMPING),
            map.getFloat(KEY_ANGULAR_DAMPING, FormBody.DEFAULT_ANGULAR_DAMPING),
            map.getFloat(KEY_GRAVITY, FormBody.DEFAULT_GRAVITY),
            map.getBool(KEY_ASLEEP),
            map.getInt(KEY_LOCK_MOVE, 0),
            map.getInt(KEY_LOCK_SPIN, 0));
    }

    private static final String[] KNOB_KEYS = {KEY_MASS, KEY_FRICTION, KEY_RESTITUTION, KEY_LINEAR_DAMPING, KEY_ANGULAR_DAMPING, KEY_GRAVITY};

    public static MapType toData(FormBody body)
    {
        return toData(body, true);
    }

    public static MapType toData(FormBody body, boolean knobs)
    {
        MapType map = new MapType();

        if (body == null)
        {
            return map;
        }

        ModifierIO.putEnabled(map, body.enabled());
        ModifierIO.putFlag(map, KEY_PASSIVE, body.passive());

        if (knobs)
        {
            ModifierIO.putFloat(map, KEY_MASS, body.mass(), FormBody.DEFAULT_MASS);
            ModifierIO.putFloat(map, KEY_FRICTION, body.friction(), FormBody.DEFAULT_FRICTION);
            ModifierIO.putFloat(map, KEY_RESTITUTION, body.restitution(), FormBody.DEFAULT_RESTITUTION);
            ModifierIO.putFloat(map, KEY_LINEAR_DAMPING, body.linearDamping(), FormBody.DEFAULT_LINEAR_DAMPING);
            ModifierIO.putFloat(map, KEY_ANGULAR_DAMPING, body.angularDamping(), FormBody.DEFAULT_ANGULAR_DAMPING);
            ModifierIO.putFloat(map, KEY_GRAVITY, body.gravity(), FormBody.DEFAULT_GRAVITY);
        }

        ModifierIO.putFlag(map, KEY_ASLEEP, body.asleep());

        if (body.lockMove() != 0)
        {
            map.putInt(KEY_LOCK_MOVE, body.lockMove());
        }

        if (body.lockSpin() != 0)
        {
            map.putInt(KEY_LOCK_SPIN, body.lockSpin());
        }

        return map;
    }

    public static boolean hasKnobs(BaseType data)
    {
        return ModifierIO.hasAny(data, KNOB_KEYS);
    }

    public static boolean isEnabled(BaseType data)
    {
        return ModifierIO.isEnabled(data);
    }

    public static boolean isPassive(BaseType data)
    {
        return data instanceof MapType map && map.getBool(KEY_PASSIVE);
    }
}
