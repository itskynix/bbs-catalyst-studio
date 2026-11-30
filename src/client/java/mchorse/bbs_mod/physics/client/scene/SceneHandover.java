package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.physics.actions.DeathActionClip;
import mchorse.bbs_mod.physics.engine.PhysicsCache;

import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;

final class SceneHandover
{
    final Film film;

    final double originX;
    final double originY;
    final double originZ;

    final WorldCollider.Window ground;

    final PhysicsCache cache;
    final Map<String, Integer> channels;

    final int bodies;

    final SceneCheckpoints checkpoints;

    final int tick;

    final SceneChanges changes;
    final Set<String> reach;
    final Map<DeathActionClip, NavigableMap<Integer, RagdollRig.Impact>> impacts;
    final boolean full;

    final float gravity;
    final float speed;
    final int collisionSteps;

    boolean stale;
    int staleFrom;

    boolean taken;

    SceneHandover(Film film, double originX, double originY, double originZ, WorldCollider.Window ground,
        PhysicsCache cache, Map<String, Integer> channels, int bodies, SceneCheckpoints checkpoints, int tick,
        SceneChanges changes, Set<String> reach, Map<DeathActionClip, NavigableMap<Integer, RagdollRig.Impact>> impacts,
        boolean full, boolean stale, int staleFrom, float gravity, float speed, int collisionSteps)
    {
        this.film = film;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.ground = ground;
        this.cache = cache;
        this.channels = channels;
        this.bodies = bodies;
        this.checkpoints = checkpoints;
        this.tick = tick;
        this.changes = changes;
        this.reach = reach;
        this.impacts = impacts;
        this.full = full;
        this.stale = stale;
        this.staleFrom = staleFrom;
        this.gravity = gravity;
        this.speed = speed;
        this.collisionSteps = collisionSteps;
    }

    void release()
    {
        if (!this.taken && this.ground != null)
        {
            this.taken = true;
            this.ground.release();
        }
    }

    SceneChanges.Change edited(Film film, BaseValue value)
    {
        SceneChanges.Change change = this.changes.affected(film, value, this.reach);
        int tick = change.tick();

        if (tick <= 0)
        {
            this.stale = true;
        }
        else if (tick != SceneChanges.NONE)
        {
            this.staleFrom = Math.min(this.staleFrom, tick);
        }

        return change;
    }
}
