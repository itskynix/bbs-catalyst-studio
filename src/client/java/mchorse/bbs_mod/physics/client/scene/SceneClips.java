package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyInterface;
import mchorse.bbs_mod.actions.types.ActionClip;
import mchorse.bbs_mod.camera.data.Point;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.PhysicsFieldForm;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.utils.clips.Clip;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import mchorse.bbs_mod.physics.actions.TearActionClip;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class SceneClips
{
    public void prepareDeaths(SceneCast cast, int tick)
    {
        for (SceneCast.Member member : cast)
        {
            for (SceneActor actor : this.scene.getActors())
            {
                if (actor.getEntity() != member.entity) continue;
                prepareDeath(actor, member, tick);
            }
        }
    }

    static void prepareDeath(SceneActor actor, SceneCast.Member member, int tick)
    {
        if (member.replay == null) return;
        var death = mchorse.bbs_mod.physics.ragdoll.DeathReplay.at(member.replay, member.replay.getTick(tick));
        boolean dead = death != null && !death.baked.get();
        boolean armed = member.replay instanceof mchorse.bbs_mod.physics.ragdoll.DeathReplay settings
            && settings.bbs_physics$deathEnabled().get();
        for (SceneRig rig : actor.getRigs())
            if (rig instanceof RagdollRig ragdoll) ragdoll.setDeathControl(armed, dead);
    }

    private final FilmScene scene;

    private final java.util.Map<mchorse.bbs_mod.physics.actions.DeathActionClip, java.util.NavigableMap<Integer, RagdollRig.Impact>> deathImpacts = new java.util.IdentityHashMap<>();

    public void clearDeathImpacts() { this.deathImpacts.clear(); }

    public void dropDeathImpactsAfter(int tick)
    {
        for (var hits : this.deathImpacts.values()) hits.tailMap(tick, false).clear();
    }

    java.util.Map<mchorse.bbs_mod.physics.actions.DeathActionClip, java.util.NavigableMap<Integer, RagdollRig.Impact>> deathImpacts()
    {
        return this.deathImpacts;
    }

    void adoptDeathImpacts(java.util.Map<mchorse.bbs_mod.physics.actions.DeathActionClip, java.util.NavigableMap<Integer, RagdollRig.Impact>> hits)
    {
        this.deathImpacts.clear();
        this.deathImpacts.putAll(hits);
    }

    public RagdollRig.Impact deathImpact(mchorse.bbs_mod.physics.actions.DeathActionClip clip, int tick)
    {
        var hits = this.deathImpacts.get(clip);
        if (hits == null) return null;
        var hit = hits.floorEntry(tick);
        return hit != null && tick - hit.getKey() <= 20 ? hit.getValue() : null;
    }

    private final Set<String> warnedTears = new HashSet<>(0);

    public SceneClips(FilmScene scene)
    {
        this.scene = scene;
    }

    public void apply(SceneCast cast, int tick)
    {
        for (SceneCast.Member member : cast)
        {
            if (member.replay == null)
            {
                continue;
            }

            int local = member.replay.getTick(tick);

            var death = mchorse.bbs_mod.physics.ragdoll.DeathReplay.at(member.replay, local);
            if (death != null && !death.baked.get() && death.tick.get() == local) this.death(member, death, tick);

            for (Clip clip : member.replay.actions.getClips(local))
            {
                if (!fires(clip, local))
                {
                    continue;
                }

                if (clip instanceof ImpulseActionClip impulse)
                {
                    this.impulse(member, impulse);
                }
                else if (clip instanceof TearActionClip tear)
                {
                    this.tear(member, tear);
                }
            }
        }

        this.fields(cast, tick);
    }


    private final List<SceneField> fields = new ArrayList<>();
    private int fieldsTick = Integer.MIN_VALUE;

    private final Set<Integer> gravityTouched = new HashSet<>();

    public void collectFields(SceneCast cast, int tick)
    {
        BodyInterface bodies = this.scene.getWorld().getBodies();

        for (int id : this.gravityTouched)
        {
            bodies.setGravityFactor(id, 1F);
        }

        this.gravityTouched.clear();
        this.fields.clear();
        this.fieldsTick = tick;

        float gravity = this.scene.getGravity();
        float dt = this.scene.getWorld().getDeltaTime();

        for (SceneCast.Member member : cast)
        {
            if (member.replay == null || member.entity == null || !member.replay.enabled.get())
            {
                continue;
            }

            FormTreeWalk.walk(member.entity.getForm(), (form, path, anchor) ->
            {
                if (form instanceof PhysicsFieldForm field)
                {
                    SceneField push = this.field(member, field, gravity, dt, tick);

                    if (push != null)
                    {
                        this.fields.add(push);
                    }
                }

                return true;
            });
        }

        for (mchorse.bbs_mod.blocks.entities.ModelBlockEntity block : modelBlocks())
        {
            mchorse.bbs_mod.utils.pose.Transform transform = block.getProperties().getTransform();
            double bx = block.getPos().getX() + 0.5D + transform.translate.x - this.scene.getOriginX();
            double by = block.getPos().getY() + transform.translate.y - this.scene.getOriginY();
            double bz = block.getPos().getZ() + 0.5D + transform.translate.z - this.scene.getOriginZ();

            if (bx * bx + by * by + bz * bz > BLOCK_REACH * BLOCK_REACH)
            {
                continue;
            }

            FormTreeWalk.walk(block.getProperties().getForm(), (form, path, anchor) ->
            {
                if (form instanceof PhysicsFieldForm field)
                {
                    double x = bx;
                    double y = by;
                    double z = bz;

                    for (Form at = field; at != null; at = at.getParentForm())
                    {
                        Vector3f translate = at.transform.get().translate;

                        x += translate.x;
                        y += translate.y;
                        z += translate.z;
                    }

                    SceneField push = SceneField.of(field, (float) x, (float) y, (float) z, gravity, dt, tick, this.gravityTouched);

                    if (push != null)
                    {
                        this.fields.add(push);
                    }
                }

                return true;
            });
        }
    }

    private static final double BLOCK_REACH = 256D;

    private static final java.util.Map<mchorse.bbs_mod.blocks.entities.ModelBlockEntity, Long> SEEN = new java.util.WeakHashMap<>();

    private static List<mchorse.bbs_mod.blocks.entities.ModelBlockEntity> modelBlocks()
    {
        long now = System.currentTimeMillis();

        for (mchorse.bbs_mod.blocks.entities.ModelBlockEntity block : mchorse.bbs_mod.client.BBSRendering.capturedModelBlocks)
        {
            SEEN.put(block, now);
        }

        List<mchorse.bbs_mod.blocks.entities.ModelBlockEntity> blocks = new ArrayList<>();

        SEEN.entrySet().removeIf((entry) -> now - entry.getValue() > 2000L || entry.getKey().isRemoved());
        blocks.addAll(SEEN.keySet());

        blocks.sort(java.util.Comparator.comparingLong((b) -> b.getPos().asLong()));

        return blocks;
    }

    public boolean releases(double x, double y, double z)
    {
        for (SceneField field : this.fields)
        {
            if (field.releases(x, y, z))
            {
                return true;
            }
        }

        return false;
    }

    private void fields(SceneCast cast, int tick)
    {
        if (this.fieldsTick != tick)
        {
            this.collectFields(cast, tick);
        }

        for (SceneField push : this.fields)
        {
            for (SceneActor actor : this.scene.getActors())
            {
                for (SceneRig rig : actor.getRigs())
                {
                    rig.impulse(this.scene.getWorld(), push);
                }
            }
        }
    }

    private SceneField field(SceneCast.Member member, PhysicsFieldForm field, float gravity, float dt, int tick)
    {
        double x = member.entity.getX() - this.scene.getOriginX();
        double y = member.entity.getY() - this.scene.getOriginY();
        double z = member.entity.getZ() - this.scene.getOriginZ();

        for (Form form = field; form != null; form = form.getParentForm())
        {
            Vector3f translate = form.transform.get().translate;

            x += translate.x;
            y += translate.y;
            z += translate.z;
        }

        return SceneField.of(field, (float) x, (float) y, (float) z, gravity, dt, tick, this.gravityTouched);
    }

    private static boolean fires(Clip clip, int tick)
    {
        if (!(clip instanceof ActionClip action) || !clip.enabled.get())
        {
            return false;
        }

        int relative = tick - clip.tick.get();

        if (relative < 0)
        {
            return false;
        }

        int frequency = action.frequency.get();

        return frequency == 0 ? relative == 0 : relative % frequency == 0;
    }

    private void impulse(SceneCast.Member member, ImpulseActionClip clip)
    {
        Point point = clip.point.get();
        Point direction = clip.direction.get();

        SceneImpulse push = SceneImpulse.of(
            (float) (point.x - this.scene.getOriginX()),
            (float) (point.y - this.scene.getOriginY()),
            (float) (point.z - this.scene.getOriginZ()),
            clip.radius.get(),
            clip.strength.get(),
            clip.radial.get() ? null : new Vector3f((float) direction.x, (float) direction.y, (float) direction.z));

        if (push == null)
        {
            return;
        }

        for (SceneActor actor : this.scene.getActors())
        {
            if (clip.onlyThisReplay.get() && actor.getEntity() != member.entity)
            {
                continue;
            }

            for (SceneRig rig : actor.getRigs())
            {
                rig.impulse(this.scene.getWorld(), push);
            }
        }
    }

    private void death(SceneCast.Member member, mchorse.bbs_mod.physics.actions.DeathActionClip clip, int tick)
    {
        Point p = clip.point.get();
        Point d = clip.direction.get();
        float x = (float) (p.x - this.scene.getOriginX());
        float y = (float) (p.y - this.scene.getOriginY());
        float z = (float) (p.z - this.scene.getOriginZ());
        Vector3f direction = new Vector3f((float) d.x, (float) d.y, (float) d.z);
        if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
            || !direction.isFinite() || direction.lengthSquared() < 1e-12F
            || !Float.isFinite(clip.strength.get())) return;
        float multiplier = member.replay instanceof mchorse.bbs_mod.physics.ragdoll.DeathReplay settings
            ? settings.bbs_physics$deathStrength().get() : 1F;
        direction.normalize().mul(clip.strength.get() * multiplier);
        RagdollRig nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (SceneActor actor : this.scene.getActors())
        {
            if (actor.getEntity() != member.entity) continue;
            for (SceneRig rig : actor.getRigs())
            {
                if (!(rig instanceof RagdollRig ragdoll)) continue;
                double candidate = ragdoll.impactDistance(this.scene.getWorld(), x, y, z);
                if (candidate < distance) { distance = candidate; nearest = ragdoll; }
            }
        }
        if (nearest != null)
        {
            var impact = nearest.impact(this.scene.getWorld(), x, y, z, direction);
            if (impact != null) this.deathImpacts.computeIfAbsent(clip, key -> new java.util.TreeMap<>()).put(tick, impact);
        }
    }

    private void tear(SceneCast.Member member, TearActionClip clip)
    {
        String bone = clip.bone.get().trim();

        if (bone.isEmpty())
        {
            return;
        }

        Point direction = clip.direction.get();
        Vector3f kick = new Vector3f((float) direction.x, (float) direction.y, (float) direction.z);

        if (kick.lengthSquared() > 1.0e-12F && kick.isFinite())
        {
            kick.normalize().mul(clip.strength.get());
        }
        else
        {
            kick.zero();
        }

        for (SceneActor actor : this.scene.getActors())
        {
            if (actor.getEntity() != member.entity)
            {
                continue;
            }

            for (SceneRig rig : actor.getRigs())
            {
                if (rig instanceof RagdollRig ragdoll && ragdoll.tear(this.scene.getWorld(), bone, kick.x, kick.y, kick.z))
                {
                    return;
                }
            }
        }

        if (this.warnedTears.add(bone))
        {
            BBSPhysics.LOGGER.warn("A tear clip names the bone '{}', which is not a ragdoll part of that actor; nothing comes off. Check the spelling, that the bone is marked up in the Collision tab, and that it is ticked on in the ragdoll modifier.", bone);
        }
    }
}
