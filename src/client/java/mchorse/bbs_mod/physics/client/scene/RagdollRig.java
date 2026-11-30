package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SwingTwistConstraint;
import com.github.stephengold.joltjni.TwoBodyConstraint;
import com.github.stephengold.joltjni.TwoBodyConstraintSettings;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EAllowedDofs;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.readonly.ConstShape;
import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;
import mchorse.bbs_mod.physics.client.collision.JoltShapes;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollAttachment;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollJoints;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollWelds;
import mchorse.bbs_mod.physics.engine.BodyDrive;
import mchorse.bbs_mod.physics.engine.KinematicDrive;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsJoints;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.ragdoll.ActiveKnob;
import mchorse.bbs_mod.physics.ragdoll.FormRagdoll;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollJoint;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RagdollRig implements SceneRig
{
    private static final float RUNAWAY_SPEED = 100F;
    private static final float RUNAWAY_SPIN = 25F;

    private final ModelForm form;
    private final String formPath;
    private final List<Part> parts = new ArrayList<>();
    private final RagdollState state = new RagdollState();
    private boolean dead;
    private boolean armed;

    public void setDeathControl(boolean armed, boolean dead) { this.armed = armed; this.dead = dead; }

    private boolean inField(BodyInterface bodies, FilmScene scene)
    {
        for (Part part : this.parts)
        {
            RVec3 p = bodies.getCenterOfMassPosition(part.id);

            if (scene.fieldReleases(p.xx(), p.yy(), p.zz()))
            {
                return true;
            }
        }

        return false;
    }

    private float authority() { return this.dead ? 0F : this.armed ? 1F : PhysicsForms.getAuthority(this.form); }

    public double impactDistance(PhysicsWorld physics, float x, float y, float z)
    {
        double nearest = Double.POSITIVE_INFINITY;
        for (Part part : this.parts)
        {
            RVec3 p = physics.getBodies().getCenterOfMassPosition(part.id);
            double dx = p.xx() - x, dy = p.yy() - y, dz = p.zz() - z;
            nearest = Math.min(nearest, dx * dx + dy * dy + dz * dz);
        }
        return nearest;
    }

    public record Impact(int bodyId, String bone, Vector3f position, Quaternionf rotation, Vector3f center) {}

    public Impact impact(PhysicsWorld physics, float x, float y, float z, Vector3f velocity)
    {
        if (!velocity.isFinite()) return null;
        BodyInterface bodies = physics.getBodies();
        Part nearest = null;
        double distance = Double.POSITIVE_INFINITY;
        for (Part part : this.parts)
        {
            if (bodies.getMotionType(part.id) != EMotionType.Dynamic) continue;
            RVec3 p = bodies.getCenterOfMassPosition(part.id);
            double dx = p.xx() - x, dy = p.yy() - y, dz = p.zz() - z;
            double candidate = dx * dx + dy * dy + dz * dz;
            if (candidate < distance) { nearest = part; distance = candidate; }
            Vec3 current = bodies.getLinearVelocity(part.id);
            bodies.setLinearVelocity(part.id, current.getX() + velocity.x, current.getY() + velocity.y, current.getZ() + velocity.z);
            bodies.activateBody(part.id);
        }
        if (nearest != null)
        {
            this.scratchPosition.set(x, y, z);
            mchorse.bbs_mod.physics.engine.PointImpact.apply(bodies, nearest.body, this.scratchPosition, new Vector3f(velocity).mul(0.5F));
            bodies.getPositionAndRotation(nearest.id, this.scratchPosition, this.scratchRotation);
            RVec3 center = bodies.getCenterOfMassPosition(nearest.id);
            return new Impact(nearest.id, nearest.bone,
                new Vector3f((float) this.scratchPosition.xx(), (float) this.scratchPosition.yy(), (float) this.scratchPosition.zz()),
                new Quaternionf(this.scratchRotation.getX(), this.scratchRotation.getY(), this.scratchRotation.getZ(), this.scratchRotation.getW()),
                new Vector3f((float) center.xx(), (float) center.yy(), (float) center.zz()));
        }
        return null;
    }

    private final List<Joint> joints = new ArrayList<>();

    private final Set<String> torn = new HashSet<>();

    private final List<TwoBodyConstraint> severed = new ArrayList<>();

    private Map<String, ModelGroup> groups = Map.of();

    private boolean kinematic = true;

    private boolean recorded;

    private boolean lost;

    private boolean runaway;

    private boolean misfed;

    private final Matrix4f base = new Matrix4f();
    private final Matrix4f baseInverse = new Matrix4f();
    private boolean baseValid;

    private final Matrix4f worldMatrix = new Matrix4f();
    private final Vector3f translation = new Vector3f();
    private final Quaternionf orientation = new Quaternionf();
    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();
    private final Vec3 linear = new Vec3();

    private final BodyDrive drive = new BodyDrive();

    private final KinematicDrive move = new KinematicDrive();

    private int dampedSteps;

    private float lastDamping = Float.NaN;
    private float lastGravity = Float.NaN;
    private float lastFriction = Float.NaN;
    private float lastMuscles = Float.NaN;
    private float lastMuscleDamping = Float.NaN;

    private final Quaternionf parentRotation = new Quaternionf();
    private final Quaternionf childRotation = new Quaternionf();
    private final Quaternionf target = new Quaternionf();
    private final Quat targetQuat = new Quat();

    private boolean muscleMisframed;

    private final Matrix4f poseFrame = new Matrix4f();

    private static final Quaternionf BUILD_POSE = new Quaternionf();
    private final ActiveRagdoll active = new ActiveRagdoll();
    private int trunkIndex = -2;
    private int[] partIds;
    private int lastIterations = -1;
    private final Quaternionf trunkTarget = new Quaternionf();
    private boolean trunkTargetValid;
    private final Vector3f pushVelocity = new Vector3f();
    private final Quaternionf inverseParent = new Quaternionf();

    private RecordedFrame frames;

    private RagdollRig(ModelForm form, String formPath)
    {
        this.form = form;
        this.formPath = formPath;
    }

    public static boolean supports(ModelForm form)
    {
        ModelInstance instance = ModelFormRenderer.getModel(form);

        if (instance == null)
        {
            BBSPhysics.LOGGER.info("A ragdoll is enabled on '{}', whose model has not finished loading; the scene will be built again when it has.", form.getDisplayName());

            return false;
        }

        if (!(instance.model instanceof Model))
        {
            BBSPhysics.LOGGER.warn("A ragdoll is enabled on '{}', but only cubic models can hand the simulated pose back to the renderer yet; its bones stay kinematic.", form.getDisplayName());

            return false;
        }

        return true;
    }

    public static RagdollRig build(PhysicsWorld physics, ModelForm form, String formPath, List<CollisionCollector.Piece> pieces, Map<String, String> welds, List<CollisionCollector.Piece> kinematic, BoneRig rig, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, ActorCollisionGroup group)
    {
        ModelInstance instance = ModelFormRenderer.getModel(form);
        Model model = instance != null && instance.model instanceof Model cubic ? cubic : null;

        if (model == null || pieces.isEmpty())
        {
            return null;
        }

        Map<String, ModelGroup> groups = new HashMap<>();

        for (ModelGroup modelGroup : model.getAllGroups())
        {
            groups.put(modelGroup.id, modelGroup);
        }

        FormRagdoll config = FormRagdolls.get(form);
        BodyInterface bodies = physics.getBodies();
        RagdollRig ragdoll = new RagdollRig(form, formPath);
        ragdoll.frames = new RecordedFrame(scene, "ragdoll/" + formPath, ragdoll.state.frame);
        Map<String, Part> byBone = new HashMap<>();

        ragdoll.groups = groups;

        Map<String, List<CollisionCollector.Piece>> welded = new HashMap<>();
        List<CollisionCollector.Piece> partPieces = new ArrayList<>(pieces.size());

        for (CollisionCollector.Piece piece : pieces)
        {
            String owner = welds.get(piece.label());

            if (owner == null)
            {
                partPieces.add(piece);
            }
            else
            {
                welded.computeIfAbsent(owner, key -> new ArrayList<>(1)).add(piece);
            }
        }

        for (CollisionCollector.Piece piece : partPieces)
        {
            MatrixCacheEntry entry = matrices.get(piece.path());

            if (entry == null || entry.matrix() == null || !groups.containsKey(piece.label()))
            {
                continue;
            }

            List<CollisionShapes.SubShape> shapes = weld(piece, welded.get(piece.label()), entry, matrices);
            ConstShape shape = JoltShapes.build(shapes);

            if (shape == null)
            {
                continue;
            }

            ragdoll.worldMatrix.set(actorWorld).mul(entry.matrix());
            ragdoll.worldMatrix.getTranslation(ragdoll.translation);
            ragdoll.worldMatrix.getUnnormalizedRotation(ragdoll.orientation);
            ragdoll.scratchPosition.set(
                ragdoll.translation.x - scene.getOriginX(),
                ragdoll.translation.y - scene.getOriginY(),
                ragdoll.translation.z - scene.getOriginZ());
            ragdoll.scratchRotation.set(ragdoll.orientation.x, ragdoll.orientation.y, ragdoll.orientation.z, ragdoll.orientation.w);

            if (!ragdoll.targetFinite(piece.label()))
            {
                continue;
            }

            BodyCreationSettings settings = new BodyCreationSettings(
                shape,
                new RVec3(ragdoll.scratchPosition.xx(), ragdoll.scratchPosition.yy(), ragdoll.scratchPosition.zz()),
                new Quat(ragdoll.scratchRotation.getX(), ragdoll.scratchRotation.getY(), ragdoll.scratchRotation.getZ(), ragdoll.scratchRotation.getW()),
                EMotionType.Kinematic,
                PhysicsLayers.BONE);

            settings.setFriction(0.6F);
            settings.setAngularDamping(PhysicsMath.bodyDamping(config.damping(), physics.getCollisionSteps()));
            settings.setGravityFactor(config.gravity());

            settings.setMotionQuality(EMotionQuality.LinearCast);

            int sub = group.claimPart();
            CollisionGroup collision = group.of(sub);

            settings.setCollisionGroup(collision);

            Body body = bodies.createBody(settings);

            JoltRelease.release(settings, shape, collision);

            bodies.addBody(body.getId(), EActivation.Activate);

            Part part = new Part(piece.label(), piece.path(), body.getId(), body, sub, scene.addChannel("ragdoll/" + piece.path()));

            ragdoll.parts.add(part);
            byBone.put(piece.label(), part);

            SceneBody debug = new SceneBody(body.getId(), 0.75F, 0.4F, 1F);

            debug.path = formPath;
            debug.bone = piece.label();
            debug.movable = true;
            debug.addShapes(shapes);
            scene.addDebugBody(debug);
        }

        if (ragdoll.parts.isEmpty())
        {
            return null;
        }

        if (config.mass() > 0F)
        {
            float total = 0F;

            for (Part part : ragdoll.parts)
            {
                ConstShape shape = part.body.getShape();
                MassProperties properties = shape.getMassProperties();

                total += properties.getMass();
                JoltRelease.release(properties, shape);
            }

            if (total > 0F)
            {
                for (Part part : ragdoll.parts)
                {
                    ConstShape shape = part.body.getShape();
                    MassProperties properties = shape.getMassProperties();

                    properties.scaleToMass(config.mass() * properties.getMass() / total);
                    part.body.getMotionProperties().setMassProperties(EAllowedDofs.All, properties);
                    JoltRelease.release(properties, shape);
                }
            }
        }

        if (!config.selfCollide())
        {
            for (int i = 0; i < ragdoll.parts.size(); i++)
            {
                for (int j = i + 1; j < ragdoll.parts.size(); j++)
                {
                    group.excuse(ragdoll.parts.get(i).sub, ragdoll.parts.get(j).sub);
                }
            }
        }

        List<CollisionCollector.Piece> candidates = new ArrayList<>(partPieces);

        candidates.addAll(kinematic);

        Map<String, String> attachment = RagdollAttachment.resolve(config, candidates, model, matrices, actorWorld);
        Map<String, CollisionCollector.Piece> kinematicByBone = new HashMap<>();

        for (CollisionCollector.Piece piece : kinematic)
        {
            kinematicByBone.put(piece.label(), piece);
        }

        for (Part part : ragdoll.parts)
        {
            String parentBone = attachment.get(part.bone);
            Part parent = byBone.get(parentBone);
            CollisionCollector.Piece kinematicParent = parent == null ? kinematicByBone.get(parentBone) : null;
            BoneRig.Part rigParent = kinematicParent == null || rig == null ? null : rig.find(kinematicParent.path());

            if (parent == null && rigParent == null)
            {
                continue;
            }

            RagdollJoint joint = config.get(part.bone);
            String parentPath = parent != null ? parent.path : kinematicParent.path();
            RagdollJoints.Built built = RagdollJoints.build(joint, part.bone, part.path, parentBone, parentPath,
                formPath, groups, matrices, actorWorld, scene, config.friction());

            if (built == null || built.settings() == null)
            {
                continue;
            }

            TwoBodyConstraintSettings settings = built.settings();
            TwoBodyConstraint constraint = settings.create(parent != null ? parent.body : rigParent.body(), part.body);

            physics.getSystem().addConstraint(constraint);
            JoltRelease.release(settings);

            Quaternionf toParent = null;
            Quaternionf toChild = null;

            if (built.frame() != null && constraint instanceof SwingTwistConstraint)
            {
                MatrixCacheEntry parentEntry = matrices.get(parentPath);
                MatrixCacheEntry childEntry = matrices.get(part.path);

                if (parentEntry != null && parentEntry.matrix() != null && childEntry != null && childEntry.matrix() != null)
                {
                    Quaternionf parentRotation = new Matrix4f(actorWorld).mul(parentEntry.matrix()).getUnnormalizedRotation(new Quaternionf()).normalize();
                    Quaternionf childRotation = new Matrix4f(actorWorld).mul(childEntry.matrix()).getUnnormalizedRotation(new Quaternionf()).normalize();

                    toParent = parentRotation.conjugate(new Quaternionf()).mul(built.frame());
                    toChild = childRotation.conjugate(new Quaternionf()).mul(built.frame());
                }
            }

            ragdoll.joints.add(new Joint(part.bone, part.path, parentBone, parentPath, constraint, toParent, toChild));

            group.excuse(part.sub, parent != null ? parent.sub : rigParent.sub());
        }

        FormRagdolls.setState(form, ragdoll.state);

        ragdoll.dampedSteps = physics.getCollisionSteps();
        ragdoll.lastDamping = config.damping();
        ragdoll.lastGravity = config.gravity();
        ragdoll.lastFriction = config.friction();
        ragdoll.applyMuscles(config.muscles(), config.muscleDamping());

        return ragdoll;
    }

    private void applySettings(PhysicsWorld physics, FormRagdoll config)
    {
        int steps = physics.getCollisionSteps();

        if (steps != this.dampedSteps || config.damping() != this.lastDamping)
        {
            this.dampedSteps = steps;
            this.lastDamping = config.damping();

            float rate = PhysicsMath.bodyDamping(config.damping(), steps);

            for (Part part : this.parts)
            {
                part.body().getMotionProperties().setAngularDamping(rate);
            }
        }

        if (config.gravity() != this.lastGravity)
        {
            this.lastGravity = config.gravity();

            for (Part part : this.parts)
            {
                part.body().getMotionProperties().setGravityFactor(config.gravity());
            }
        }

        if (config.friction() != this.lastFriction)
        {
            this.lastFriction = config.friction();

            for (Joint joint : this.joints)
            {
                if (joint.constraint instanceof SwingTwistConstraint cone)
                {
                    cone.setMaxFrictionTorque(config.friction());
                }
            }
        }

        if (config.muscles() != this.lastMuscles || config.muscleDamping() != this.lastMuscleDamping)
        {
            this.applyMuscles(config.muscles(), config.muscleDamping());
        }
    }

    private void applyMuscles(float strength, float damping)
    {
        this.lastMuscles = strength;
        this.lastMuscleDamping = damping;

        for (Joint joint : this.joints)
        {
            if (joint.constraint instanceof SwingTwistConstraint cone && joint.toParent != null)
            {
                PhysicsJoints.muscle(cone, strength, damping);
            }
        }
    }

    private void aimMuscles(MatrixCache matrices, Matrix4f actorWorld, float strength, float brace)
    {
        if (strength <= 0F || matrices == null)
        {
            return;
        }

        for (Joint joint : this.joints)
        {
            if (joint.toParent == null || !(joint.constraint instanceof SwingTwistConstraint cone) || !cone.getEnabled())
            {
                continue;
            }

            MatrixCacheEntry parentEntry = matrices.get(joint.parentPath);
            MatrixCacheEntry childEntry = matrices.get(joint.childPath);

            if (parentEntry == null || parentEntry.matrix() == null || childEntry == null || childEntry.matrix() == null)
            {
                continue;
            }

            this.worldMatrix.set(actorWorld).mul(parentEntry.matrix()).getUnnormalizedRotation(this.parentRotation);
            this.worldMatrix.set(actorWorld).mul(childEntry.matrix()).getUnnormalizedRotation(this.childRotation);
            this.parentRotation.normalize();
            this.childRotation.normalize();

            this.target.set(joint.toParent).conjugate()
                .mul(this.parentRotation.conjugate(this.inverseParent).mul(this.childRotation))
                .mul(joint.toChild);

            if (!PhysicsMath.finite(this.target.w))
            {
                continue;
            }

            if (brace > 0F)
            {
                this.target.slerp(BUILD_POSE, Math.min(1F, brace));
            }

            this.targetQuat.set(this.target.x, this.target.y, this.target.z, this.target.w);
            cone.setTargetOrientationCs(this.targetQuat);
        }
    }

    private static List<CollisionShapes.SubShape> weld(CollisionCollector.Piece piece, List<CollisionCollector.Piece> welded, MatrixCacheEntry own, MatrixCache matrices)
    {
        if (welded == null || welded.isEmpty())
        {
            return piece.shapes();
        }

        List<CollisionShapes.SubShape> shapes = new ArrayList<>(piece.shapes());
        Matrix4f inverse = new Matrix4f(own.matrix()).invert();

        for (CollisionCollector.Piece part : welded)
        {
            MatrixCacheEntry entry = matrices.get(part.path());

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            Matrix4f relative = new Matrix4f(inverse).mul(entry.matrix());

            for (CollisionShapes.SubShape sub : part.shapes())
            {
                shapes.add(CollisionShapes.carry(sub, relative));
            }
        }

        return shapes;
    }

    private void reportRunaway(BodyInterface bodies, Part part, int tick, float authority, float timeScale)
    {
        if (this.runaway)
        {
            return;
        }

        Vec3 velocity = bodies.getLinearVelocity(part.id);
        Vec3 spin = bodies.getAngularVelocity(part.id);

        float speed = length(velocity.getX(), velocity.getY(), velocity.getZ());
        float turn = length(spin.getX(), spin.getY(), spin.getZ());

        if (speed * timeScale < RUNAWAY_SPEED && turn * timeScale < RUNAWAY_SPIN)
        {
            return;
        }

        this.runaway = true;

        BBSPhysics.LOGGER.warn(
            "Ragdoll runaway on '{}', bone '{}' at tick {}: speed {} blocks/s, spin {} rad/s, handle {}, at ({}, {}, {}) in scene coordinates.",
            this.form.getDisplayName(), part.bone, tick,
            String.format("%.1f", speed), String.format("%.1f", turn), String.format("%.3f", authority),
            String.format("%.2f", this.scratchPosition.xx()),
            String.format("%.2f", this.scratchPosition.yy()),
            String.format("%.2f", this.scratchPosition.zz()));
    }

    private static float length(float x, float y, float z)
    {
        return (float) Math.sqrt(x * x + y * y + z * z);
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public PoseEvaluation.Kind poseKind()
    {
        return PoseEvaluation.Kind.RAGDOLL;
    }

    @Override
    public void update(RigUpdate update)
    {
        this.drive.setDeltaTime(update.physics.getDeltaTime());
        this.move.setDeltaTime(update.physics.getDeltaTime());

        PhysicsWorld physics = update.physics;
        FilmScene scene = update.scene;
        MatrixCache matrices = update.matrices;
        Matrix4f actorWorld = update.actorWorld;
        boolean reset = update.reset;

        this.captureBase(matrices, actorWorld);

        FormRagdoll config = FormRagdolls.get(this.form);

        boolean floated = !reset && !this.dead && scene != null && this.inField(physics.getBodies(), scene);
        BodyInterface bodies = physics.getBodies();
        Part trunk = this.trunk();
        int trunkId = trunk == null ? -1 : trunk.id;

        boolean active = this.active.begin(this.form, scene == null ? null : scene.getActiveState(), bodies, trunkId,
            !this.kinematic && !reset, !reset && !this.dead && !floated, config.muscles(), config.muscleDamping());

        if (active)
        {
            config = config.withMuscleTone(this.active.tone, this.active.toneDamping);
        }

        if (this.dead || floated) config = config.withMuscles(0F);
        this.applySettings(physics, config);
        this.applyIterations(active ? (int) this.active.knob(ActiveKnob.ITERATIONS) : 0);

        if (reset)
        {
            this.untear(bodies);
        }

        float authority = floated ? 0F : this.authority();

        if (active)
        {
            authority *= this.active.authorityScale;
        }
        boolean wanted = authority >= 1F;
        boolean put = reset;

        if (wanted != this.kinematic)
        {
            for (Part part : this.parts)
            {
                if (this.torn.contains(part.bone))
                {
                    continue;
                }

                bodies.setMotionType(part.id, wanted ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.Activate);

                bodies.setObjectLayer(part.id, wanted ? PhysicsLayers.BONE : PhysicsLayers.MOVING);
            }

            this.kinematic = wanted;

            put |= wanted;
        }

        if (!this.kinematic)
        {
            this.aimMuscles(matrices, actorWorld, this.dead ? 0F : config.muscles(), active ? this.active.brace : 0F);
        }

        this.trunkTargetValid = false;

        for (Part part : this.parts)
        {
            MatrixCacheEntry entry = matrices == null ? null : matrices.get(part.path);

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            boolean torn = this.torn.contains(part.bone);
            float effective = torn ? 0F : authority;

            this.worldMatrix.set(actorWorld).mul(entry.matrix());
            this.worldMatrix.getTranslation(this.translation);
            this.worldMatrix.getUnnormalizedRotation(this.orientation);

            if (part == trunk)
            {
                this.trunkTarget.set(this.orientation).normalize();
                this.trunkTargetValid = PhysicsMath.finite(this.trunkTarget.w);
            }

            this.scratchPosition.set(
                this.translation.x - scene.getOriginX(),
                this.translation.y - scene.getOriginY(),
                this.translation.z - scene.getOriginZ());
            this.scratchRotation.set(this.orientation.x, this.orientation.y, this.orientation.z, this.orientation.w);

            if (!this.targetFinite(part.bone))
            {
                continue;
            }

            if (put && !torn)
            {
                this.move.place(bodies, part.id, this.scratchPosition, this.scratchRotation);
            }
            else if (this.kinematic && !torn)
            {
                this.move.move(bodies, part.id, this.scratchPosition, this.scratchRotation);
            }
            else if (effective > 0F)
            {
                this.drive(bodies, part, PhysicsMath.grip(effective));
            }
        }

        if (active)
        {
            this.active.after(physics, bodies, trunkId, this.trunkTargetValid ? this.trunkTarget : null, this.partIds(), !this.kinematic);
        }
    }

    private Part trunk()
    {
        if (this.trunkIndex == -2)
        {
            this.trunkIndex = -1;

            Set<String> hanging = new HashSet<>();

            for (Joint joint : this.joints)
            {
                hanging.add(joint.child);
            }

            for (int i = 0; i < this.parts.size(); i++)
            {
                if (!hanging.contains(this.parts.get(i).bone))
                {
                    this.trunkIndex = i;

                    break;
                }
            }

            if (this.trunkIndex < 0 && !this.parts.isEmpty())
            {
                this.trunkIndex = 0;
            }
        }

        return this.trunkIndex < 0 ? null : this.parts.get(this.trunkIndex);
    }

    private int[] partIds()
    {
        if (this.partIds == null)
        {
            this.partIds = new int[this.parts.size()];

            for (int i = 0; i < this.partIds.length; i++)
            {
                this.partIds[i] = this.parts.get(i).id;
            }
        }

        return this.partIds;
    }

    private void applyIterations(int iterations)
    {
        if (iterations == this.lastIterations)
        {
            return;
        }

        this.lastIterations = iterations;

        for (Part part : this.parts)
        {
            part.body().getMotionProperties().setNumVelocityStepsOverride(iterations);
            part.body().getMotionProperties().setNumPositionStepsOverride(iterations);
        }
    }

    private float hitSpeed(BodyInterface bodies, SceneImpulse push)
    {
        float fastest = 0F;

        for (Part part : this.parts)
        {
            bodies.getPosition(part.id, this.scratchPosition);

            if (push.velocityAt((float) this.scratchPosition.xx(), (float) this.scratchPosition.yy(), (float) this.scratchPosition.zz(), this.pushVelocity))
            {
                fastest = Math.max(fastest, this.pushVelocity.length());
            }
        }

        return fastest;
    }

    private void releaseForHit(BodyInterface bodies)
    {
        for (Part part : this.parts)
        {
            if (!this.torn.contains(part.bone))
            {
                bodies.setMotionType(part.id, EMotionType.Dynamic, EActivation.Activate);
                bodies.setObjectLayer(part.id, PhysicsLayers.MOVING);
            }
        }

        this.kinematic = false;
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("ragdoll/" + this.formPath);
        memory.write(this.kinematic);
        memory.write(this.lost);

        for (Part part : this.parts)
        {
            memory.write(this.torn.contains(part.bone));
        }

        for (Joint joint : this.joints)
        {
            memory.write(this.severed.contains(joint.constraint));
        }

        this.active.remember(memory);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("ragdoll/" + this.formPath);

        BodyInterface bodies = physics.getBodies();

        this.kinematic = memory.readBoolean();
        this.lost = memory.readBoolean();
        this.torn.clear();

        for (Part part : this.parts)
        {
            if (memory.readBoolean())
            {
                this.torn.add(part.bone);
            }
        }

        this.severed.clear();

        for (Joint joint : this.joints)
        {
            boolean severed = memory.readBoolean();

            if (severed)
            {
                this.severed.add(joint.constraint);
            }

            joint.constraint.setEnabled(!severed);
        }

        this.active.recall(memory);
        this.lastIterations = -1;

        for (Part part : this.parts)
        {
            boolean free = !this.kinematic || this.torn.contains(part.bone);
            EMotionType type = free ? EMotionType.Dynamic : EMotionType.Kinematic;
            int layer = free ? PhysicsLayers.MOVING : PhysicsLayers.BONE;

            if (bodies.getMotionType(part.id) != type)
            {
                bodies.setMotionType(part.id, type, EActivation.DontActivate);
            }

            if (bodies.getObjectLayer(part.id) != layer)
            {
                bodies.setObjectLayer(part.id, layer);
            }
        }

        this.dampedSteps = -1;
        this.lastDamping = Float.NaN;
        this.lastGravity = Float.NaN;
        this.lastFriction = Float.NaN;
        this.lastMuscles = Float.NaN;
        this.lastMuscleDamping = Float.NaN;
    }

    public boolean tear(PhysicsWorld physics, String bone, float kickX, float kickY, float kickZ)
    {
        Part found = null;

        for (Part part : this.parts)
        {
            if (part.bone.equals(bone))
            {
                found = part;

                break;
            }
        }

        if (found == null)
        {
            return false;
        }

        BodyInterface bodies = physics.getBodies();

        for (Joint joint : this.joints)
        {
            boolean severs = this.comesOff(joint.child, bone) != this.comesOff(joint.parent, bone);

            if (severs && joint.constraint.getEnabled())
            {
                joint.constraint.setEnabled(false);
                this.severed.add(joint.constraint);
            }
        }

        for (Part part : this.parts)
        {
            if (!this.comesOff(part.bone, bone))
            {
                continue;
            }

            this.torn.add(part.bone);

            bodies.setMotionType(part.id, EMotionType.Dynamic, EActivation.Activate);
            bodies.setObjectLayer(part.id, PhysicsLayers.MOVING);
        }

        if ((kickX != 0F || kickY != 0F || kickZ != 0F) && Float.isFinite(kickX) && Float.isFinite(kickY) && Float.isFinite(kickZ))
        {
            Vec3 velocity = bodies.getLinearVelocity(found.id);

            this.linear.set(velocity.getX() + kickX, velocity.getY() + kickY, velocity.getZ() + kickZ);
            bodies.setLinearVelocity(found.id, this.linear);
        }

        bodies.activateBody(found.id);

        return true;
    }

    private void untear(BodyInterface bodies)
    {
        if (this.torn.isEmpty())
        {
            return;
        }

        for (TwoBodyConstraint constraint : this.severed)
        {
            constraint.setEnabled(true);
        }

        this.severed.clear();

        for (Part part : this.parts)
        {
            if (!this.torn.contains(part.bone))
            {
                continue;
            }

            bodies.setMotionType(part.id, this.kinematic ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.Activate);
            bodies.setObjectLayer(part.id, this.kinematic ? PhysicsLayers.BONE : PhysicsLayers.MOVING);
        }

        this.torn.clear();
    }

    private boolean comesOff(String bone, String torn)
    {
        return bone.equals(torn) || this.isTreeDescendant(bone, torn);
    }

    private boolean isTreeDescendant(String bone, String ancestor)
    {
        ModelGroup group = this.groups.get(bone);
        ModelGroup parent = group == null ? null : group.parent;

        while (parent != null)
        {
            if (parent.id.equals(ancestor))
            {
                return true;
            }

            parent = parent.parent;
        }

        return false;
    }

    @Override
    public void impulse(PhysicsWorld physics, SceneImpulse push)
    {
        BodyInterface bodies = physics.getBodies();
        float speed = this.active.isOn() ? this.hitSpeed(bodies, push) : 0F;

        if (this.kinematic && this.active.releases(speed))
        {
            this.releaseForHit(bodies);
        }

        for (Part part : this.parts)
        {
            if (this.kinematic && !this.torn.contains(part.bone))
            {
                continue;
            }

            push.apply(bodies, part.id);
        }

        if (speed > 0F && !this.kinematic)
        {
            Part trunk = this.trunk();

            this.active.hit(speed);

            if (trunk != null)
            {
                this.active.remember(bodies, trunk.id, true);
            }
        }
    }

    private void drive(BodyInterface bodies, Part part, float authority)
    {
        if (this.drive.apply(bodies, part.id, this.scratchPosition, this.scratchRotation, authority))
        {
            return;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The drive for bone '{}' of a ragdoll on '{}' came out unusable — {}, handle {} — so the part falls free instead. The pose it is pulled towards is broken.",
                part.bone, this.form.getDisplayName(), this.drive.describe(), authority);
        }
    }

    private boolean targetFinite(String bone)
    {
        if (PhysicsMath.finite(this.scratchPosition.xx()) && PhysicsMath.finite(this.scratchPosition.yy()) && PhysicsMath.finite(this.scratchPosition.zz())
            && PhysicsMath.finite(this.scratchRotation.getX()) && PhysicsMath.finite(this.scratchRotation.getY()) && PhysicsMath.finite(this.scratchRotation.getZ()) && PhysicsMath.finite(this.scratchRotation.getW()))
        {
            return true;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The target pose for bone '{}' of a ragdoll on '{}' is unusable — position ({}, {}, {}), rotation ({}, {}, {}, {}) — so the part is left to itself. The pose it is pulled towards is broken.",
                bone, this.form.getDisplayName(),
                this.scratchPosition.xx(), this.scratchPosition.yy(), this.scratchPosition.zz(),
                this.scratchRotation.getX(), this.scratchRotation.getY(), this.scratchRotation.getZ(), this.scratchRotation.getW());
        }

        return false;
    }


    @Override
    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {
        if (!this.baseValid)
        {
            this.translation.zero();
            this.orientation.identity();

            for (Part part : this.parts)
            {
                cache.write(tick, part.channel, this.translation, this.orientation, PhysicsCache.SILENT);
            }

            return;
        }

        this.frames.write(cache, tick, this.base);
        BodyInterface bodies = physics.getBodies();
        float authority = this.authority();

        for (Part part : this.parts)
        {
            bodies.getPositionAndRotation(part.id, this.scratchPosition, this.scratchRotation);

            if (!PhysicsMath.finite(this.scratchPosition.xx()) || !PhysicsMath.finite(this.scratchPosition.yy()) || !PhysicsMath.finite(this.scratchPosition.zz())
                || !PhysicsMath.finite(this.scratchRotation.getX()) || !PhysicsMath.finite(this.scratchRotation.getY()) || !PhysicsMath.finite(this.scratchRotation.getZ()) || !PhysicsMath.finite(this.scratchRotation.getW()))
            {
                if (!this.lost)
                {
                    this.lost = true;

                    BBSPhysics.LOGGER.warn("The bone '{}' of a ragdoll on '{}' left the world at tick {}; it is drawn from its keyframes from here on. Something handed it an impossible push — the warnings above this line, if there are any, say who.", part.bone, this.form.getDisplayName(), tick);
                }

                this.translation.zero();
                this.orientation.identity();

                cache.write(tick, part.channel, this.translation, this.orientation, PhysicsCache.SILENT);

                continue;
            }

            this.reportRunaway(bodies, part, tick, authority, physics.getDeltaTime() / PhysicsWorld.TICK);

            float effective = this.torn.contains(part.bone) ? 0F : authority;

            this.orientation.set(this.scratchRotation.getX(), this.scratchRotation.getY(), this.scratchRotation.getZ(), this.scratchRotation.getW());
            this.poseFrame.translationRotate(
                (float) (this.scratchPosition.xx() + scene.getOriginX()),
                (float) (this.scratchPosition.yy() + scene.getOriginY()),
                (float) (this.scratchPosition.zz() + scene.getOriginZ()),
                this.orientation);

            this.poseFrame.rotateY(MathUtils.PI);
            this.baseInverse.mul(this.poseFrame, this.poseFrame);

            this.poseFrame.getTranslation(this.translation);
            this.poseFrame.getUnnormalizedRotation(this.orientation);

            cache.write(tick, part.channel, this.translation, this.orientation, effective);
        }
    }

    @Override
    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        boolean jumped = teleport || !this.recorded;
        this.frames.read(cache, tick, jumped);
        boolean recorded = false;
        float authority = 1F;

        for (Part part : this.parts)
        {
            if (cache.read(tick, part.channel, this.translation, this.orientation))
            {
                float partAuthority = cache.readAuthority(tick, part.channel);

                this.state.set(part.bone, this.translation, this.orientation, partAuthority, jumped);

                authority = recorded ? Math.min(authority, partAuthority) : partAuthority;
                recorded = true;
            }
        }

        this.recorded = recorded;

        this.state.setRecorded(recorded);
        this.state.setAuthority(authority, jumped);
    }

    @Override
    public void bake(PhysicsCache cache, int tick, PhysicsBake bake)
    {
        this.readCache(cache, tick, true);

        if (this.recorded)
        {
            bake.bones(this.form, this.formPath);
        }
    }

    @Override
    public void captureFrame(RigUpdate update)
    {
        this.captureBase(update.matrices, update.actorWorld);
    }

    @Override
    public boolean needsRenderFrame()
    {
        return this.state.isActive();
    }

    @Override
    public void renderFrame(RigUpdate update)
    {
        this.captureFrame(update);
        if (this.baseValid) this.state.frame.render(this.base);
    }

    private void captureBase(MatrixCache matrices, Matrix4f actorWorld)
    {
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(this.formPath);

        if (entry == null || entry.matrix() == null)
        {
            this.baseValid = false;

            return;
        }

        this.base.set(actorWorld).mul(entry.matrix()).rotateY(MathUtils.PI);
        this.baseInverse.set(this.base).invert();
        this.baseValid = true;
    }

    @Override
    public void release()
    {
        FormRagdolls.setState(this.form, null);

        for (Joint joint : this.joints)
        {
            JoltRelease.release(joint.constraint());
        }
    }

    private record Part(String bone, String path, int id, Body body, int sub, int channel)
    {}

    private record Joint(String child, String childPath, String parent, String parentPath, TwoBodyConstraint constraint, Quaternionf toParent, Quaternionf toChild)
    {}
}
