package mchorse.bbs_mod.film;

import mchorse.bbs_mod.forms.entities.IEntity;

import java.util.Map;
import java.util.WeakHashMap;

public final class LocomotionState
{
    public static final float SPRINT_SPEED = 5.612F;

    private static final Map<IEntity, LocomotionState> STATES = new WeakHashMap<>();

    public float forwardSpeed;
    public float strafeSpeed;
    public float speed;
    public float normalizedSpeed;
    public float direction;

    private LocomotionState()
    {}

    public static LocomotionState of(IEntity entity)
    {
        LocomotionState state = STATES.get(entity);

        return state == null ? new LocomotionState() : state;
    }

    static LocomotionState get(IEntity entity)
    {
        return STATES.computeIfAbsent(entity, (e) -> new LocomotionState());
    }

    static void forget(IEntity entity)
    {
        STATES.remove(entity);
    }

    void set(double vx, double vz, float yaw)
    {
        double radians = Math.toRadians(yaw);
        double sin = Math.sin(radians);
        double cos = Math.cos(radians);

        this.forwardSpeed = (float) (-vx * sin + vz * cos);
        this.strafeSpeed = (float) (-vx * cos - vz * sin);
        this.speed = (float) Math.sqrt(vx * vx + vz * vz);
        this.normalizedSpeed = Math.min(1F, this.speed / SPRINT_SPEED);
        this.direction = this.speed < 1.0E-3F ? 0F : (float) Math.toDegrees(Math.atan2(this.strafeSpeed, this.forwardSpeed));
    }
}
