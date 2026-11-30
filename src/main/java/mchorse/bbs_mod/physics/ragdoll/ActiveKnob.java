package mchorse.bbs_mod.physics.ragdoll;

public enum ActiveKnob
{
    STRENGTH("bbs_physics:active_strength", 0F, 0F, 1F),
    BALANCE("bbs_physics:active_balance", 0.6F, 0F, 1F),
    FALL_ANGLE("bbs_physics:active_fall_angle", 50F, 5F, 120F),
    RECOVERY("bbs_physics:active_recovery", 0.5F, 0F, 2F),
    IMPACT("bbs_physics:active_impact", 0.6F, 0F, 2F),
    REFLEX("bbs_physics:active_reflex", 0.5F, 0F, 1F),
    BOUNCE("bbs_physics:active_bounce", 0.1F, 0F, 1F),
    STIFFNESS("bbs_physics:active_stiffness", 0.7F, 0F, 1F),
    DAMPING("bbs_physics:active_damping", 0.6F, 0F, 1F),
    SLEEP_SPEED("bbs_physics:active_sleep_speed", 0.08F, 0F, 2F),
    ITERATIONS("bbs_physics:active_iterations", 0F, 0F, 16F);

    public final String id;
    public final float fallback;
    public final float min;
    public final float max;

    ActiveKnob(String id, float fallback, float min, float max)
    {
        this.id = id;
        this.fallback = fallback;
        this.min = min;
        this.max = max;
    }
}
