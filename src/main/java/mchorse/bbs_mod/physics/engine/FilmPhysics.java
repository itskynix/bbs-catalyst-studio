package mchorse.bbs_mod.physics.engine;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.settings.values.numeric.ValueFloat;
import mchorse.bbs_mod.settings.values.numeric.ValueInt;

public class FilmPhysics extends ValueGroup
{
    public static final String KEY = "bbs_physics:physics";

    private static final FilmPhysics DEFAULTS = new FilmPhysics();

    public final ValueFloat gravity = new ValueFloat("gravity", PhysicsWorld.EARTH_GRAVITY, 0F, 40F);

    public final ValueFloat speed = new ValueFloat("speed", 1F, 0.1F, 4F);

    public final ValueInt collisionSteps = new ValueInt("collision_steps", PhysicsWorld.COLLISION_STEPS, 1, 8);

    public final ValueInt worldRadius = new ValueInt("world_radius", 32, 8, 96);

    public final ValueInt worldBelow = new ValueInt("world_below", 32, 4, 128);

    public final ValueInt worldAbove = new ValueInt("world_above", 24, 4, 128);

    public FilmPhysics()
    {
        super(KEY);

        this.add(this.gravity);
        this.add(this.speed);
        this.add(this.collisionSteps);
        this.add(this.worldRadius);
        this.add(this.worldBelow);
        this.add(this.worldAbove);
    }

    public static FilmPhysics of(Film film)
    {
        return film instanceof PhysicsFilm physics ? physics.bbs_physics$physics() : DEFAULTS;
    }

    public void resetAll()
    {
        this.gravity.reset();
        this.speed.reset();
        this.collisionSteps.reset();
        this.worldRadius.reset();
        this.worldBelow.reset();
        this.worldAbove.reset();
    }
}
