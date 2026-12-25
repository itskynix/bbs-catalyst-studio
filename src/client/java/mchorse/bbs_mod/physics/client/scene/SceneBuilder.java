package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyLockWrite;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.film.DoorCollision;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.forms.forms.StructureForm;
import mchorse.bbs_mod.physics.structure.StructureDestruction;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.chain.FormChain;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollWelds;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import mchorse.bbs_mod.physics.collision.FormCollisions;
import mchorse.bbs_mod.physics.engine.FilmPhysics;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import net.minecraft.client.MinecraftClient;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class SceneBuilder
{
    private final FilmScene scene;
    private final PhysicsWorld world;

    private int group;

    SceneBuilder(FilmScene scene, PhysicsWorld world)
    {
        this.scene = scene;
        this.world = world;
    }

    static int debris(SceneCast cast)
    {
        int[] count = {0};

        for (SceneCast.Member member : cast)
        {
            FormTreeWalk.walk(member.entity.getForm(), (form, path, anchor) ->
            {
                if (form instanceof StructureForm structure && StructureDestruction.isEnabled(form))
                {
                    count[0] += StructureRig.bodies(structure);
                }

                return true;
            });
        }

        return count[0];
    }

    WorldCollider.Window buildGround(SceneCast cast, WorldCollider.Window adopted)
    {
        List<double[]> centers = new ArrayList<>(1);

        centers.add(new double[] {this.scene.getOriginX(), this.scene.getOriginY(), this.scene.getOriginZ()});

        for (SceneCast.Member member : cast)
        {
            Form root = member.entity.getForm();

            if (root != null && PhysicsForms.isSimulatedTree(root))
            {
                centers.add(new double[] {member.entity.getX(), member.entity.getY(), member.entity.getZ()});
            }
        }

        FilmPhysics physics = FilmPhysics.of(this.scene.getFilm());
        WorldCollider.Window window;

        if (adopted != null && adopted.radius() == physics.worldRadius.get() && adopted.below() == physics.worldBelow.get()
            && adopted.above() == physics.worldAbove.get()
            && adopted.covers(centers, this.scene.getOriginX(), this.scene.getOriginY(), this.scene.getOriginZ()))
        {
            window = WorldCollider.adopt(this.world, adopted, this.scene.groundBodies());
        }
        else
        {
            window = WorldCollider.build(this.world, MinecraftClient.getInstance().world,
                this.scene.getOriginX(), this.scene.getOriginY(), this.scene.getOriginZ(), centers,
                physics.worldRadius.get(), physics.worldBelow.get(), physics.worldAbove.get(), this.scene.groundBodies());
        }

        if (window.boxes() == 0)
        {
            BoxShape slab = new BoxShape(16F, 0.5F, 16F);
            BodyCreationSettings floor = new BodyCreationSettings(
                slab, new RVec3(0D, -0.5D, 0D), Quat.sIdentity(),
                EMotionType.Static, PhysicsLayers.STATIC);

            int floorId = this.world.getBodies().createAndAddBody(floor, EActivation.DontActivate);

            JoltRelease.release(floor, slab);

            this.scene.addFloor(new SceneBody(floorId, 16F, 0.5F, 16F, 0.35F, 0.35F, 0.4F));
        }

        return window;
    }

    List<SceneActor> buildActors(SceneCast cast)
    {
        List<SceneActor> actors = new ArrayList<>();

        for (SceneCast.Member member : cast)
        {
            this.scene.channelActor(member.replay.getId());
            SceneActor actor = this.buildActor(member);

            if (actor != null)
            {
                actors.add(actor);
            }
        }

        this.linkChainTargets(actors);

        return actors;
    }

    private SceneActor buildActor(SceneCast.Member member)
    {
        this.scene.building = member.entity;

        try
        {
            return this.buildActorBodies(member);
        }
        finally
        {
            this.scene.building = null;
        }
    }

    private SceneActor buildActorBodies(SceneCast.Member member)
    {
        IEntity entity = member.entity;
        Form root = entity.getForm();

        if (!FormTreeWalk.any(root, (form) -> PhysicsForms.isSimulated(form) || FormCollisions.has(form)
            || DoorCollision.isSolid(form)))
        {
            return null;
        }

        this.awaitModels(root);

        MatrixCache matrices = this.evaluate(entity, root);

        if (matrices == null)
        {
            return null;
        }

        Matrix4f actorWorld = this.scene.actorWorld(entity);
        List<SceneRig> rigs = new ArrayList<>();

        List<CollisionCollector.Piece> pieces = CollisionCollector.collectActor(root, matrices);
        List<ChainModel> chainModels = chainModels(root);

        ActorCollisionGroup actorGroup = new ActorCollisionGroup(this.group, pieces.size() + chainBudget(chainModels) * 2);

        this.group += 1;

        List<ClaimedChain> chains = claimChains(chainModels, pieces);
        List<ClaimedRagdoll> ragdolls = this.claimRagdolls(root, pieces);

        BoneRig bones = BoneRig.build(this.world, root, matrices, this.scene, pieces, actorGroup);

        if (bones != null)
        {
            rigs.add(bones);
        }

        for (ClaimedRagdoll claim : ragdolls)
        {
            List<CollisionCollector.Piece> kinematic = new ArrayList<>(0);

            for (CollisionCollector.Piece piece : pieces)
            {
                if (RagdollWelds.isBonePiece(piece, claim.formPath()))
                {
                    kinematic.add(piece);
                }
            }

            RagdollRig ragdoll = RagdollRig.build(this.world, claim.form(), claim.formPath(), claim.claimed(),
                claim.welds(), kinematic, bones, matrices, actorWorld, this.scene, actorGroup);

            if (ragdoll == null)
            {
                BBSPhysics.LOGGER.warn("No ragdoll part of '{}' could be built; its bones have no bodies until the scene is rebuilt.", claim.form().getDisplayName());
            }
            else
            {
                rigs.add(ragdoll);
            }
        }

        this.buildFormRigs(root, matrices, actorWorld, rigs);

        for (ClaimedChain claim : chains)
        {
            BoneChainRig chain = BoneChainRig.build(this.world, claim.form(), claim.formPath(), claim.claimed(),
                bones, matrices, actorWorld, this.scene, actorGroup);

            if (chain != null)
            {
                rigs.add(chain);
            }
        }

        if (rigs.isEmpty())
        {
            return null;
        }

        actorGroup.seal();

        SceneActor actor = new SceneActor(entity, rigs, actorGroup, new RigUpdate(this.world, this.scene));
        SceneClips.prepareDeath(actor, member, 0);

        actor.drive(this.scene, true);

        return actor;
    }

    private void buildFormRigs(Form root, MatrixCache matrices, Matrix4f actorWorld, List<SceneRig> rigs)
    {
        List<Found> bodies = new ArrayList<>(0);
        List<Found> cloths = new ArrayList<>(0);
        List<Found> balloons = new ArrayList<>(0);
        List<Found> chains = new ArrayList<>(0);
        List<Found> structures = new ArrayList<>(0);
        List<Found> doors = new ArrayList<>(0);

        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (PhysicsForms.isBody(form))
            {
                bodies.add(new Found(form, path));
            }
            else if (form instanceof StructureForm && StructureDestruction.isEnabled(form))
            {
                structures.add(new Found(form, path));
            }
            else if (form instanceof ClothForm)
            {
                cloths.add(new Found(form, path));
            }
            else if (form instanceof DoorForm || form instanceof OpenableForm)
            {
                doors.add(new Found(form, path));
            }
            else if (form instanceof BalloonForm)
            {
                balloons.add(new Found(form, path));
            }
            else if (form instanceof ChainForm)
            {
                chains.add(new Found(form, path));
            }

            return true;
        });

        for (Found found : bodies)
        {
            rigs.add(BodyRig.build(this.world, found.form(), found.path(), matrices, this.scene));
        }

        for (Found found : cloths)
        {
            add(rigs, ClothRig.build(this.world, (ClothForm) found.form(), found.path(), matrices, actorWorld, this.scene, this.group++));
        }

        for (Found found : structures)
        {
            add(rigs, StructureRig.build(this.world, (StructureForm) found.form(), found.path(), matrices, actorWorld, this.scene));
        }

        for (Found found : doors)
        {
            add(rigs, DoorRig.build(this.world, (BlockForm) found.form(), found.path(), matrices));
        }

        for (Found found : balloons)
        {
            add(rigs, BalloonRig.build(this.world, (BalloonForm) found.form(), found.path(), matrices, actorWorld, this.scene));
        }

        for (Found found : chains)
        {
            add(rigs, ChainRig.build(this.world, (ChainForm) found.form(), found.path(), matrices, actorWorld, this.scene, this.group++));
        }
    }

    private static void add(List<SceneRig> rigs, SceneRig rig)
    {
        if (rig != null)
        {
            rigs.add(rig);
        }
    }

    private record Found(Form form, String path)
    {}

    private void linkChainTargets(List<SceneActor> actors)
    {
        Map<Integer, Body> candidates = new HashMap<>(0);

        for (SceneActor actor : actors)
        {
            for (SceneRig rig : actor.getRigs())
            {
                if (rig instanceof BodyRig body && body.getPath().isEmpty())
                {
                    Body reference = this.bodyRef(body.getBodyId());

                    if (reference != null)
                    {
                        candidates.put(body.getBodyId(), reference);
                    }
                }
            }
        }

        if (candidates.isEmpty())
        {
            return;
        }

        for (SceneActor actor : actors)
        {
            for (SceneRig rig : actor.getRigs())
            {
                if (rig instanceof ChainRig chain)
                {
                    chain.linkTargets(this.world, candidates);
                }
            }
        }
    }

    private Body bodyRef(int id)
    {
        BodyLockWrite lock = new BodyLockWrite(this.world.getSystem().getBodyLockInterface(), id);

        try
        {
            return lock.succeeded() ? lock.getBody() : null;
        }
        finally
        {
            lock.releaseLock();
            JoltRelease.release(lock);
        }
    }

    private List<ClaimedRagdoll> claimRagdolls(Form root, List<CollisionCollector.Piece> pieces)
    {
        List<ClaimedRagdoll> claims = new ArrayList<>(0);

        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (PhysicsForms.isBody(form))
            {
                return false;
            }

            if (!(form instanceof ModelForm model) || !FormRagdolls.isEnabled(model) || !RagdollRig.supports(model))
            {
                return true;
            }

            FormRagdoll config = FormRagdolls.get(model);
            Map<String, String> welds = RagdollWelds.resolve(config, pieces, path, model);
            List<CollisionCollector.Piece> claimed = claim(pieces, path,
                (piece) -> config.isPart(piece.label()) || welds.containsKey(piece.label()));

            if (!claimed.isEmpty())
            {
                claims.add(new ClaimedRagdoll(model, path, config, welds, claimed));
            }

            return true;
        });

        return claims;
    }

    private void awaitModels(Form root)
    {
        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (form instanceof ModelForm model && ModelFormRenderer.getModel(model) == null)
            {
                this.scene.await(model);
            }

            return true;
        });
    }

    private static List<ChainModel> chainModels(Form root)
    {
        List<ChainModel> found = new ArrayList<>(0);

        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (form instanceof ModelForm model && FormChains.isEnabled(model))
            {
                found.add(new ChainModel(model, path));
            }

            return true;
        });

        return found;
    }

    private static List<ClaimedChain> claimChains(List<ChainModel> models, List<CollisionCollector.Piece> pieces)
    {
        List<ClaimedChain> claims = new ArrayList<>(0);

        for (ChainModel found : models)
        {
            FormChain config = FormChains.get(found.form());

            claims.add(new ClaimedChain(found.form(), found.path(),
                claim(pieces, found.path(), (piece) -> config.claims(piece.label()))));
        }

        return claims;
    }

    private static List<CollisionCollector.Piece> claim(List<CollisionCollector.Piece> pieces, String formPath, java.util.function.Predicate<CollisionCollector.Piece> wanted)
    {
        List<CollisionCollector.Piece> claimed = new ArrayList<>(0);

        for (int i = pieces.size() - 1; i >= 0; i--)
        {
            CollisionCollector.Piece piece = pieces.get(i);

            if (RagdollWelds.isBonePiece(piece, formPath) && wanted.test(piece))
            {
                claimed.add(pieces.remove(i));
            }
        }

        java.util.Collections.reverse(claimed);

        return claimed;
    }

    private static int chainBudget(List<ChainModel> models)
    {
        int count = 0;

        for (ChainModel found : models)
        {
            count += FormChains.get(found.form()).bones().size();
        }

        return count;
    }

    private MatrixCache evaluate(IEntity entity, Form root)
    {
        try
        {
            return FilmScene.evaluatePose(entity, root);
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.warn("An actor's pose could not be evaluated while building the scene; it gets no physics until the cast is rebuilt.", e);

            return null;
        }
    }

    private record ClaimedRagdoll(ModelForm form, String formPath, FormRagdoll config, Map<String, String> welds, List<CollisionCollector.Piece> claimed)
    {}

    private record ClaimedChain(ModelForm form, String formPath, List<CollisionCollector.Piece> claimed)
    {}

    private record ChainModel(ModelForm form, String path)
    {}
}
