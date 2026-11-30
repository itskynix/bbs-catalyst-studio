package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import org.joml.Matrix4f;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollPoseApplier;

import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.physics.forms.PhysicsBodyState;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.forms.PhysicsAnchor;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.List;

public final class SceneActor
{
    private static final Map<IEntity, SceneActor> LIVE = new IdentityHashMap<>();
    private final IEntity entity;

    private final List<SceneRig> rigs;

    private final ActorCollisionGroup group;

    private final RigUpdate update;
    private final Map<SceneRig, PoseEvaluation> evaluations = new IdentityHashMap<>();

    private final Map<SceneRig, Walk> walks = new IdentityHashMap<>();

    private boolean steady;

    private final Set<SceneRig> settled = Collections.newSetFromMap(new IdentityHashMap<>());

    private ScenePoses.Actor poses;

    private final List<Form> forms = new ArrayList<>();

    private String[] framePaths = new String[0];
    private PhysicsBodyState[] frameStates = new PhysicsBodyState[0];

    private final SharedWalk shared = new SharedWalk();

    private boolean unshared;

    private boolean broken;

    public SceneActor(IEntity entity, List<SceneRig> rigs, ActorCollisionGroup group, RigUpdate update)
    {
        this.entity = entity;
        this.rigs = new ArrayList<>(rigs);
        this.group = group;
        this.update = update;
        LIVE.put(entity, this);

        Map<Form, Integer> order = new IdentityHashMap<>();
        FormTreeWalk.walk(entity.getForm(), (form, path, anchor) ->
        {
            order.put(form, order.size());
            return true;
        });
        this.rigs.sort(Comparator.comparingInt((SceneRig rig) -> order.getOrDefault(rig.getForm(), -1))
            .thenComparingInt(rig -> rig.poseKind().ordinal()));

        for (SceneRig rig : this.rigs)
        {
            this.evaluations.put(rig, new PoseEvaluation(rig.getForm(), rig.poseKind()));
        }
    }

    public IEntity getEntity()
    {
        return this.entity;
    }

    public List<SceneRig> getRigs()
    {
        return this.rigs;
    }

    void plan(boolean anchored, ScenePoses.Actor poses)
    {
        this.walks.clear();
        this.settled.clear();
        this.steady = !anchored;
        this.shared.step = Long.MIN_VALUE;
        this.poses = anchored ? null : poses;
        this.forms.clear();

        if (anchored)
        {
            return;
        }

        Map<Form, String> paths = new IdentityHashMap<>();
        List<String> framePaths = new ArrayList<>();
        List<PhysicsBodyState> frameStates = new ArrayList<>();

        FormTreeWalk.walk(this.entity.getForm(), (form, path, bone) ->
        {
            paths.put(form, path);
            this.forms.add(form);

            PhysicsBodyState state = PhysicsForms.getState(form);

            if (state != null)
            {
                framePaths.add(path);
                frameStates.add(state);
            }

            return true;
        });

        this.framePaths = framePaths.toArray(new String[0]);
        this.frameStates = frameStates.toArray(new PhysicsBodyState[0]);

        for (SceneRig rig : this.rigs)
        {
            if (rig.getForm() != null && !this.inheritsPhysics(rig, paths))
            {
                this.settled.add(rig);
            }
        }
    }

    private boolean inheritsPhysics(SceneRig rig, Map<Form, String> paths)
    {
        String path = paths.get(rig.getForm());

        if (path == null)
        {
            return true;
        }

        for (SceneRig other : this.rigs)
        {
            if (other == rig || other.getForm() == null)
            {
                continue;
            }

            if (other.getForm() == rig.getForm())
            {
                if (takesIn(rig.poseKind(), other.poseKind()))
                {
                    return true;
                }

                continue;
            }

            String above = paths.get(other.getForm());

            if (above == null || (above.isEmpty() ? !path.isEmpty() : path.startsWith(above + "/")))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean takesIn(PoseEvaluation.Kind kind, PoseEvaluation.Kind component)
    {
        return kind != PoseEvaluation.Kind.BODY && (component == PoseEvaluation.Kind.BODY
            || kind == PoseEvaluation.Kind.CHAIN && component == PoseEvaluation.Kind.RAGDOLL);
    }

    public void drive(FilmScene scene, boolean reset)
    {
        Form root = this.entity.getForm();

        if (root == null)
        {
            return;
        }

        try
        {
            for (SceneRig rig : this.rigs)
            {
                boolean walked = reset ? this.shared(scene, rig, true) : this.reuse(scene, rig);

                if (!walked)
                {
                    this.sample(scene, rig, reset);
                }

                rig.update(this.update);
            }

            this.broken = false;
        }
        catch (Throwable e)
        {
            this.failed(e);
        }
    }

    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, PhysicsCache pending, int tick, boolean staging)
    {
        for (SceneRig rig : this.rigs)
        {
            if (rig.getForm() == null)
            {
                continue;
            }

            try
            {
                if (staging)
                {
                    if (!this.shared(scene, rig, false))
                    {
                        this.sample(scene, rig, false);
                    }

                    this.keep(scene, rig);
                }
                else if ((!this.settled.contains(rig) || !this.reuse(scene, rig)) && !this.shared(scene, rig, false))
                {
                    this.sample(scene, rig, false);
                }
            }
            catch (Throwable e)
            {
                this.failed(e);
                rig.readCache(pending, tick, true);
                continue;
            }

            rig.captureFrame(this.update);
            rig.record(physics, scene, cache, tick);
            rig.readCache(pending, tick, true);
        }
    }

    private void failed(Throwable e)
    {
        if (!this.broken)
        {
            this.broken = true;
            BBSPhysics.LOGGER.warn("An actor's pose could not be evaluated for physics; its bodies hold still until it recovers.", e);
        }
    }

    private void sample(FilmScene scene, SceneRig rig, boolean reset)
    {
        this.sample(scene, rig, reset, 1F, true);
    }

    private void keep(FilmScene scene, SceneRig rig)
    {
        if (!this.steady)
        {
            return;
        }

        Walk walk = this.walks.computeIfAbsent(rig, (key) -> new Walk());

        walk.step = scene.stepIndex();
        walk.matrices = this.update.matrices;
        walk.actorWorld.set(this.update.actorWorld);
        walk.body = PhysicsForms.getState(rig.getForm());

        if (walk.body != null)
        {
            walk.parentFrame.set(walk.body.getWalkParentFrame());
        }
    }

    private boolean reuse(FilmScene scene, SceneRig rig)
    {
        Walk walk = this.steady ? this.walks.get(rig) : null;

        if (walk == null || walk.step != scene.stepIndex())
        {
            return false;
        }

        this.update.on(walk.matrices, walk.actorWorld, false);

        if (walk.body != null)
        {
            walk.body.captureWalkParentFrame(walk.parentFrame);
        }

        return true;
    }

    private static final class Walk
    {
        private long step = Long.MIN_VALUE;
        private MatrixCache matrices;
        private final Matrix4f actorWorld = new Matrix4f();
        private final Matrix4f parentFrame = new Matrix4f();
        private PhysicsBodyState body;
    }

    private boolean shared(FilmScene scene, SceneRig rig, boolean reset)
    {
        if (!this.steady || this.unshared || rig.getForm() == null)
        {
            return false;
        }

        PoseEvaluation evaluation = this.evaluations.get(rig);

        if (!reset && evaluation.takesIn(this.forms))
        {
            return false;
        }

        SharedWalk walk = this.shared;

        if (walk.step != scene.stepIndex())
        {
            int tick = scene.posedTick();
            ScenePoses.Pose kept = this.poses == null ? null : this.poses.get(tick);

            walk.frames(this.framePaths.length);

            if (kept != null && Arrays.equals(kept.frames, this.framePaths))
            {
                walk.matrices = kept.matrices();
                kept.actorWorld(walk.actorWorld);

                for (int i = 0; i < this.framePaths.length; i++)
                {
                    kept.parentFrame(i, walk.parentFrames[i]);
                }
            }
            else
            {
                this.sample(scene, rig, reset);

                if (evaluation.tookIn())
                {
                    this.unshared = true;
                    BBSPhysics.LOGGER.warn("A pose walk expected to be the animation alone took in the simulation; this actor's walks are no longer shared.");

                    return true;
                }

                walk.matrices = this.update.matrices;
                walk.actorWorld.set(this.update.actorWorld);

                for (int i = 0; i < this.frameStates.length; i++)
                {
                    walk.parentFrames[i].set(this.frameStates[i].getWalkParentFrame());
                }

                if (this.poses != null)
                {
                    this.poses.put(tick, walk.matrices, walk.actorWorld, this.framePaths, walk.parentFrames);
                }
            }

            walk.step = scene.stepIndex();
        }

        this.update.on(walk.matrices, walk.actorWorld, reset);

        for (int i = 0; i < this.frameStates.length; i++)
        {
            this.frameStates[i].captureWalkParentFrame(walk.parentFrames[i]);
        }

        return true;
    }

    private static final class SharedWalk
    {
        private long step = Long.MIN_VALUE;
        private MatrixCache matrices;
        private final Matrix4f actorWorld = new Matrix4f();
        private Matrix4f[] parentFrames = new Matrix4f[0];

        private void frames(int count)
        {
            if (this.parentFrames.length != count)
            {
                this.parentFrames = new Matrix4f[count];

                for (int i = 0; i < count; i++)
                {
                    this.parentFrames[i] = new Matrix4f();
                }
            }
        }
    }

    private void sample(FilmScene scene, SceneRig rig, boolean reset, float transition, boolean anchored)
    {
        Form root = this.entity.getForm();
        FilmScene.ensureAnimators(root);
        boolean evaluating = RagdollPoseApplier.isEvaluating();

        try (PoseEvaluation ignored = this.evaluations.get(rig).enter())
        {
            RagdollPoseApplier.setEvaluating(reset);
            MatrixCache matrices = FormUtilsClient.getRenderer(root).collectMatrices(this.entity, transition);
            Matrix4f actorWorld = scene.actorWorld(this.entity, transition, anchored);
            this.update.on(matrices, actorWorld, reset);
        }
        finally
        {
            RagdollPoseApplier.setEvaluating(evaluating);
        }
    }

    public static Anchor releaseAnchor(Anchor anchor)
    {
        if (anchor == null || !anchor.isFadeOut()) return anchor;
        for (SceneActor actor : LIVE.values())
        {
            Form root = actor.entity.getForm();
            if (root == null || FilmMatrices.getAnchor(actor.entity) != anchor) continue;
            var body = PhysicsForms.getState(root);
            var ragdoll = root instanceof ModelForm model ? FormRagdolls.getState(model) : null;
            boolean physical = body != null && body.isSimulated() || ragdoll != null && ragdoll.isActive();
            float authority = PhysicsForms.getAuthority(root);
            if (physical && authority > 0F && authority < 1F)
            {
                return PhysicsAnchor.release(anchor, authority);
            }
        }
        return anchor;
    }

    public static void prepareRender(IEntity entity, Map<String, IEntity> entities, float transition)
    {
        prepareRender(entity, entities, transition, true);
    }

    public static void prepareRender(IEntity entity, Map<String, IEntity> entities, float transition, boolean anchored)
    {
        prepareRender(entity, entities, transition, anchored, Collections.newSetFromMap(new IdentityHashMap<>()));
    }

    private static void prepareRender(IEntity entity, Map<String, IEntity> entities, float transition,
        boolean anchored, Set<IEntity> visited)
    {
        if (entity == null || entity.getForm() == null || !visited.add(entity)) return;
        var anchor = anchored ? FilmMatrices.getAnchor(entity) : null;
        if (anchor != null)
        {
            prepareRender(entities.get(anchor.replay), entities, transition, true, visited);
            if (anchor.previous != null) prepareRender(entities.get(anchor.previous.replay), entities, transition, true, visited);
        }
        SceneActor actor = LIVE.get(entity);
        if (actor == null) return;
        try
        {
            for (SceneRig rig : actor.rigs)
            {
                if (!rig.needsRenderFrame()) continue;
                actor.sample(actor.update.scene, rig, false, transition, anchored);
                rig.renderFrame(actor.update);
            }
        }
        catch (Throwable e)
        {
            actor.failed(e);
        }
    }

    public void remember(RigMemory memory)
    {
        for (SceneRig rig : this.rigs)
        {
            rig.remember(memory);
        }
    }

    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        for (SceneRig rig : this.rigs)
        {
            rig.recall(memory, physics);
        }
    }

    public void readCache(PhysicsCache cache, int tick, boolean jumped)
    {
        for (SceneRig rig : this.rigs)
        {
            rig.readCache(cache, tick, jumped);
        }
    }

    void republish(PhysicsCache staging, int tick)
    {
        for (SceneRig rig : this.rigs)
        {
            if (rig.getForm() != null)
            {
                rig.readCache(staging, tick, true);
            }
        }
    }

    public void release()
    {
        LIVE.remove(this.entity, this);
        for (SceneRig rig : this.rigs)
        {
            rig.release();
        }

        if (this.group != null)
        {
            this.group.release();
        }
    }

}
