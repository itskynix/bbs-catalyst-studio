package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SphereShape;
import com.github.stephengold.joltjni.SwingTwistConstraint;
import com.github.stephengold.joltjni.SwingTwistConstraintSettings;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.enumerate.EOverrideMassProperties;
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
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.chain.FormChain;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;
import mchorse.bbs_mod.physics.client.collision.JoltShapes;
import mchorse.bbs_mod.physics.collision.CollisionKind;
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
import mchorse.bbs_mod.physics.ragdoll.RagdollState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class BoneChainRig implements SceneRig
{
    private static final float TWIST_DEGREES = 45F;

    private static final float MIN_LENGTH = 0.05F;

    private static final float INERTIA_RADIUS = 0.02F;

    private final ModelForm form;
    private final String formPath;
    private final RagdollState state = new RagdollState();

    private final List<Segment> segments = new ArrayList<>();
    private final List<Joint> joints = new ArrayList<>();

    private final List<Pin> pins = new ArrayList<>();

    private final Matrix4f base = new Matrix4f();
    private final Matrix4f baseInverse = new Matrix4f();
    private boolean baseValid;

    private final Matrix4f worldMatrix = new Matrix4f();
    private final Matrix4f poseFrame = new Matrix4f();
    private final Vector3f translation = new Vector3f();
    private final Quaternionf orientation = new Quaternionf();
    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();
    private final RVec3 currentPosition = new RVec3();
    private final Quat currentRotation = new Quat();
    private final Vec3 linear = new Vec3();

    private final BodyDrive drive = new BodyDrive();

    private final KinematicDrive move = new KinematicDrive();

    private boolean kinematic;
    private boolean recorded;
    private boolean lost;
    private boolean misfed;

    private float lastStiffness = Float.NaN;
    private float lastDamping = Float.NaN;
    private float lastGravity = Float.NaN;
    private float lastFalloff = Float.NaN;
    private float lastBend = Float.NaN;

    private int dampedSteps;

    private BoneChainRig(ModelForm form, String formPath)
    {
        this.form = form;
        this.formPath = formPath;
    }

    public static BoneChainRig build(PhysicsWorld physics, ModelForm form, String formPath, List<CollisionCollector.Piece> claimed, BoneRig rig, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, ActorCollisionGroup group)
    {
        FormChain config = FormChains.get(form);

        if (!config.enabled() || config.bones().isEmpty())
        {
            return null;
        }

        Map<String, CollisionCollector.Piece> marked = new HashMap<>();

        for (CollisionCollector.Piece piece : claimed)
        {
            marked.put(piece.label(), piece);
        }

        ModelInstance instance = ModelFormRenderer.getModel(form);

        if (instance == null)
        {
            BBSPhysics.LOGGER.info("A chain modifier is on '{}', whose model has not finished loading; the scene will be built again when it has.", form.getDisplayName());

            return null;
        }

        if (!(instance.model instanceof Model model))
        {
            BBSPhysics.LOGGER.warn("A chain modifier is on '{}', but only cubic models can hand the simulated pose back to the renderer; its bones stay animated.", form.getDisplayName());

            return null;
        }

        Map<String, ModelGroup> groups = new HashMap<>();

        for (ModelGroup modelGroup : model.getAllGroups())
        {
            groups.put(modelGroup.id, modelGroup);
        }

        BoneChainRig chain = new BoneChainRig(form, formPath);
        BodyInterface bodies = physics.getBodies();
        Map<String, Segment> byBone = new HashMap<>();

        for (String bone : config.bones())
        {
            ModelGroup boneGroup = groups.get(bone);
            String path = StringUtils.combinePaths(formPath, bone);
            MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);

            if (boneGroup == null || entry == null || entry.matrix() == null)
            {
                continue;
            }

            CollisionCollector.Piece piece = marked.get(bone);
            List<CollisionShapes.SubShape> shapes = piece == null ? null : piece.shapes();
            boolean collides = shapes != null && !shapes.isEmpty();

            Vector3f towards = childDirection(boneGroup, formPath, matrices, entry);
            float length = Math.max(towards.length(), MIN_LENGTH);

            towards.normalize();

            ConstShape shape = collides ? JoltShapes.build(shapes) : JoltShapes.leaf(new CollisionShapes.SubShape(
                CollisionKind.CAPSULE,
                new Vector3f(INERTIA_RADIUS, Math.max(length / 2F - INERTIA_RADIUS, 0.005F), INERTIA_RADIUS),
                new Vector3f(towards).mul(length / 2F),
                new Quaternionf().rotationTo(new Vector3f(0F, 1F, 0F), towards)));

            if (shape == null)
            {
                continue;
            }

            chain.worldMatrix.set(actorWorld).mul(entry.matrix());
            chain.worldMatrix.getTranslation(chain.translation);
            chain.worldMatrix.getUnnormalizedRotation(chain.orientation);

            boolean kinematic = PhysicsForms.isKinematic(form);

            BodyCreationSettings settings = new BodyCreationSettings(
                shape,
                new RVec3(
                    chain.translation.x - scene.getOriginX(),
                    chain.translation.y - scene.getOriginY(),
                    chain.translation.z - scene.getOriginZ()),
                new Quat(chain.orientation.x, chain.orientation.y, chain.orientation.z, chain.orientation.w),
                kinematic ? EMotionType.Kinematic : EMotionType.Dynamic,
                layer(collides, kinematic));

            settings.setFriction(0.4F);
            settings.setRestitution(0.05F);
            settings.setGravityFactor(config.gravity());
            settings.setAngularDamping(PhysicsMath.bodyDamping(config.damping(), physics.getCollisionSteps()));
            settings.setLinearDamping(PhysicsMath.bodyDamping(config.damping(), physics.getCollisionSteps()));
            settings.setMotionQuality(EMotionQuality.LinearCast);

            MassProperties mass = new MassProperties().setMass(Math.max(config.mass(), 0.01F) / config.bones().size());

            settings.setMassPropertiesOverride(mass);
            settings.setOverrideMassProperties(EOverrideMassProperties.CalculateInertia);

            int sub = group.claimChain();
            CollisionGroup collision = group.of(sub);

            settings.setCollisionGroup(collision);

            Body body = bodies.createBody(settings);

            JoltRelease.release(settings, shape, mass, collision);

            bodies.addBody(body.getId(), EActivation.Activate);

            Segment segment = new Segment(bone, path, body.getId(), body, sub, scene.addChannel("bone_chain/" + path), collides);

            chain.segments.add(segment);
            byBone.put(bone, segment);

            if (collides)
            {
                SceneBody debug = new SceneBody(body.getId(), 0.4F, 1F, 0.75F);

                debug.addShapes(shapes);
                scene.addDebugBody(debug);
            }
        }

        if (chain.segments.isEmpty())
        {
            return null;
        }

        chain.kinematic = PhysicsForms.isKinematic(form);

        if (!config.selfCollision())
        {
            for (int i = 0; i < chain.segments.size(); i++)
            {
                for (int j = i + 1; j < chain.segments.size(); j++)
                {
                    group.excuse(chain.segments.get(i).sub, chain.segments.get(j).sub);
                }
            }
        }

        Map<String, Integer> depths = new HashMap<>();
        Map<String, String> roots = new HashMap<>();
        Map<String, Integer> lengths = new HashMap<>();

        for (Segment segment : chain.segments)
        {
            ModelGroup above = groups.get(segment.bone);
            String root = segment.bone;
            int depth = 0;

            above = above == null ? null : above.parent;

            while (above != null && byBone.containsKey(above.id))
            {
                root = above.id;
                depth += 1;
                above = above.parent;
            }

            depths.put(segment.bone, depth);
            roots.put(segment.bone, root);
            lengths.merge(root, depth + 1, Math::max);
        }

        for (Segment segment : chain.segments)
        {
            ModelGroup boneGroup = groups.get(segment.bone);
            ModelGroup parentGroup = boneGroup == null ? null : boneGroup.parent;
            Segment parent = parentGroup == null ? null : byBone.get(parentGroup.id);

            Body anchorBody;
            int anchorSub;

            if (parent != null)
            {
                anchorBody = parent.body;
                anchorSub = parent.sub;
            }
            else
            {
                Anchor made = chain.anchorFor(physics, parentGroup, formPath, rig, matrices, actorWorld, scene, group);

                if (made == null)
                {
                    continue;
                }

                anchorBody = made.body();
                anchorSub = made.sub();
            }

            int index = depths.getOrDefault(segment.bone, 0);
            int count = lengths.getOrDefault(roots.get(segment.bone), index + 1);

            chain.joints.add(new Joint(chain.joint(physics, scene, anchorBody, segment, matrices, actorWorld, config, index, count), index, count));

            group.excuse(segment.sub, anchorSub);
        }

        FormChains.setState(form, chain.state);

        chain.dampedSteps = physics.getCollisionSteps();

        return chain;
    }

    private static Vector3f childDirection(ModelGroup group, String formPath, MatrixCache matrices, MatrixCacheEntry entry)
    {
        Matrix4f inverse = new Matrix4f(entry.matrix()).invert();

        for (ModelGroup child : group.children)
        {
            MatrixCacheEntry childEntry = matrices.get(StringUtils.combinePaths(formPath, child.id));

            if (childEntry == null || childEntry.matrix() == null)
            {
                continue;
            }

            Vector3f local = new Matrix4f(inverse).mul(childEntry.matrix()).getTranslation(new Vector3f());

            if (local.lengthSquared() > 1.0e-8F)
            {
                return local;
            }
        }

        return new Vector3f(0F, -0.15F, 0F);
    }

    private Anchor anchorFor(PhysicsWorld physics, ModelGroup parentGroup, String formPath, BoneRig rig, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, ActorCollisionGroup group)
    {
        if (parentGroup == null)
        {
            return null;
        }

        String path = StringUtils.combinePaths(formPath, parentGroup.id);
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        if (rig != null)
        {
            BoneRig.Part part = rig.find(path);

            if (part != null)
            {
                return new Anchor(part.body(), part.sub());
            }
        }

        for (Pin pin : this.pins)
        {
            if (pin.path.equals(path))
            {
                return new Anchor(pin.body, pin.sub);
            }
        }

        this.worldMatrix.set(actorWorld).mul(entry.matrix());
        this.worldMatrix.getTranslation(this.translation);
        this.worldMatrix.getUnnormalizedRotation(this.orientation);

        int sub = group.claimChain();

        SphereShape handle = new SphereShape(0.02F);
        BodyCreationSettings settings = new BodyCreationSettings(
            handle,
            new RVec3(
                this.translation.x - scene.getOriginX(),
                this.translation.y - scene.getOriginY(),
                this.translation.z - scene.getOriginZ()),
            new Quat(this.orientation.x, this.orientation.y, this.orientation.z, this.orientation.w),
            EMotionType.Kinematic,
            PhysicsLayers.GHOST);
        CollisionGroup collision = group.of(sub);

        settings.setCollisionGroup(collision);

        Body body = physics.getBodies().createBody(settings);

        JoltRelease.release(settings, handle, collision);

        physics.getBodies().addBody(body.getId(), EActivation.Activate);

        this.pins.add(new Pin(path, body.getId(), body, sub));

        return new Anchor(body, sub);
    }

    private SwingTwistConstraint joint(PhysicsWorld physics, FilmScene scene, Body anchor, Segment segment, MatrixCache matrices, Matrix4f actorWorld, FormChain config, int index, int count)
    {
        MatrixCacheEntry entry = matrices.get(segment.path);

        this.worldMatrix.set(actorWorld).mul(entry.matrix());
        this.worldMatrix.getTranslation(this.translation);
        this.worldMatrix.getUnnormalizedRotation(this.orientation);

        RVec3 point = new RVec3(
            this.translation.x - scene.getOriginX(),
            this.translation.y - scene.getOriginY(),
            this.translation.z - scene.getOriginZ());

        Vector3f axis = this.orientation.transform(new Vector3f(0F, -1F, 0F)).normalize();
        Vector3f plane = PhysicsMath.perpendicular(axis);

        SwingTwistConstraintSettings settings = new SwingTwistConstraintSettings();

        settings.setPosition1(point);
        settings.setPosition2(point);
        settings.setTwistAxis1(new Vec3(axis.x, axis.y, axis.z));
        settings.setTwistAxis2(new Vec3(axis.x, axis.y, axis.z));
        settings.setPlaneAxis1(new Vec3(plane.x, plane.y, plane.z));
        settings.setPlaneAxis2(new Vec3(plane.x, plane.y, plane.z));
        settings.setNormalHalfConeAngle((float) Math.toRadians(config.bend()));
        settings.setPlaneHalfConeAngle((float) Math.toRadians(config.bend()));
        settings.setTwistMinAngle((float) Math.toRadians(-TWIST_DEGREES));
        settings.setTwistMaxAngle((float) Math.toRadians(TWIST_DEGREES));

        SwingTwistConstraint constraint = (SwingTwistConstraint) settings.create(anchor, segment.body);

        physics.getSystem().addConstraint(constraint);
        JoltRelease.release(settings);

        PhysicsJoints.tune(constraint, config.stiffness(), config.damping(), index, count, 1F - config.falloff());

        return constraint;
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public PoseEvaluation.Kind poseKind()
    {
        return PoseEvaluation.Kind.CHAIN;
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

        this.captureFrame(update);
        this.applySettings(physics);

        BodyInterface bodies = physics.getBodies();

        float authority = PhysicsForms.getAuthority(this.form);
        boolean wanted = authority >= 1F;
        boolean put = reset;

        for (Pin pin : this.pins)
        {
            MatrixCacheEntry entry = matrices == null ? null : matrices.get(pin.path);

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            this.worldMatrix.set(actorWorld).mul(entry.matrix());

            this.worldMatrix.getTranslation(this.translation);
            this.worldMatrix.getUnnormalizedRotation(this.orientation);

            this.scratchPosition.set(
                this.translation.x - scene.getOriginX(),
                this.translation.y - scene.getOriginY(),
                this.translation.z - scene.getOriginZ());
            this.scratchRotation.set(this.orientation.x, this.orientation.y, this.orientation.z, this.orientation.w);

            if (reset)
            {
                this.move.place(bodies, pin.id, this.scratchPosition, this.scratchRotation);
            }
            else
            {
                this.move.move(bodies, pin.id, this.scratchPosition, this.scratchRotation);
            }
        }

        if (wanted != this.kinematic)
        {
            for (Segment segment : this.segments)
            {
                bodies.setMotionType(segment.id, wanted ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.Activate);
                bodies.setObjectLayer(segment.id, layer(segment.collides, wanted));
            }

            this.kinematic = wanted;

            put |= wanted;
        }

        for (Segment segment : this.segments)
        {
            MatrixCacheEntry entry = matrices == null ? null : matrices.get(segment.path);

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            this.worldMatrix.set(actorWorld).mul(entry.matrix());

            this.worldMatrix.getTranslation(this.translation);
            this.worldMatrix.getUnnormalizedRotation(this.orientation);

            this.scratchPosition.set(
                this.translation.x - scene.getOriginX(),
                this.translation.y - scene.getOriginY(),
                this.translation.z - scene.getOriginZ());
            this.scratchRotation.set(this.orientation.x, this.orientation.y, this.orientation.z, this.orientation.w);

            if (put)
            {
                this.move.place(bodies, segment.id, this.scratchPosition, this.scratchRotation);
            }
            else if (this.kinematic)
            {
                this.move.move(bodies, segment.id, this.scratchPosition, this.scratchRotation);
            }
            else if (authority > 0F)
            {
                this.drive(bodies, segment, authority);
            }
        }
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("bone_chain/" + this.formPath);
        memory.write(this.kinematic);
        memory.write(this.lost);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("bone_chain/" + this.formPath);

        BodyInterface bodies = physics.getBodies();
        boolean kinematic = memory.readBoolean();

        if (kinematic != this.kinematic)
        {
            for (Segment segment : this.segments)
            {
                bodies.setMotionType(segment.id, kinematic ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.DontActivate);
                bodies.setObjectLayer(segment.id, layer(segment.collides, kinematic));
            }

            this.kinematic = kinematic;
        }

        this.lost = memory.readBoolean();

        this.lastStiffness = Float.NaN;
        this.lastDamping = Float.NaN;
        this.lastGravity = Float.NaN;
        this.lastFalloff = Float.NaN;
        this.lastBend = Float.NaN;
        this.dampedSteps = -1;
    }

    @Override
    public void impulse(PhysicsWorld physics, SceneImpulse push)
    {
        if (PhysicsForms.getAuthority(this.form) >= 1F)
        {
            return;
        }

        BodyInterface bodies = physics.getBodies();

        for (Segment segment : this.segments)
        {
            bodies.getPositionAndRotation(segment.id, this.currentPosition, this.currentRotation);

            if (!push.velocityAt((float) this.currentPosition.xx(), (float) this.currentPosition.yy(), (float) this.currentPosition.zz(), this.translation))
            {
                continue;
            }

            Vec3 velocity = bodies.getLinearVelocity(segment.id);

            this.linear.set(
                velocity.getX() + this.translation.x,
                velocity.getY() + this.translation.y,
                velocity.getZ() + this.translation.z);

            if (PhysicsMath.finite(this.linear))
            {
                bodies.setLinearVelocity(segment.id, this.linear);
                bodies.activateBody(segment.id);
            }
        }
    }

    private void applySettings(PhysicsWorld physics)
    {
        FormChain config = FormChains.get(this.form);

        float gravity = config.gravity();

        if (gravity != this.lastGravity)
        {
            for (Segment segment : this.segments)
            {
                physics.getBodies().setGravityFactor(segment.id, gravity);
            }

            this.lastGravity = gravity;
        }

        float stiffness = config.stiffness();
        float damping = config.damping();
        float falloff = config.falloff();
        float bend = config.bend();
        int steps = physics.getCollisionSteps();

        if (stiffness != this.lastStiffness || damping != this.lastDamping || falloff != this.lastFalloff)
        {
            for (Joint joint : this.joints)
            {
                PhysicsJoints.tune(joint.constraint(), stiffness, damping, joint.index(), joint.count(), 1F - falloff);
            }

            this.lastFalloff = falloff;
        }

        if (bend != this.lastBend)
        {
            for (Joint joint : this.joints)
            {
                joint.constraint().setNormalHalfConeAngle((float) Math.toRadians(bend));
                joint.constraint().setPlaneHalfConeAngle((float) Math.toRadians(bend));
            }

            this.lastBend = bend;
        }

        if (damping != this.lastDamping || steps != this.dampedSteps)
        {
            float rate = PhysicsMath.bodyDamping(damping, steps);

            for (Segment segment : this.segments)
            {
                segment.body().getMotionProperties().setLinearDamping(rate);
                segment.body().getMotionProperties().setAngularDamping(rate);
            }

            this.dampedSteps = steps;
        }

        this.lastStiffness = stiffness;
        this.lastDamping = damping;
    }

    private void drive(BodyInterface bodies, Segment segment, float authority)
    {
        if (this.drive.apply(bodies, segment.id, this.scratchPosition, this.scratchRotation, authority))
        {
            return;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The drive for the chain bone '{}' of '{}' came out unusable — {} — so the strand is left to itself. The pose it is pulled towards is broken.",
                segment.bone, this.form.getDisplayName(), this.drive.describe());
        }
    }

    @Override
    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {
        float authority = PhysicsForms.getAuthority(this.form);

        if (!this.baseValid)
        {
            this.translation.zero();
            this.orientation.identity();

            for (Segment segment : this.segments)
            {
                cache.write(tick, segment.channel, this.translation, this.orientation, PhysicsCache.SILENT);
            }

            return;
        }

        BodyInterface bodies = physics.getBodies();

        for (Segment segment : this.segments)
        {
            bodies.getPositionAndRotation(segment.id, this.scratchPosition, this.scratchRotation);

            if (!PhysicsMath.finite(this.scratchPosition.xx()) || !PhysicsMath.finite(this.scratchPosition.yy()) || !PhysicsMath.finite(this.scratchPosition.zz())
                || !PhysicsMath.finite(this.scratchRotation.getX()) || !PhysicsMath.finite(this.scratchRotation.getY())
                || !PhysicsMath.finite(this.scratchRotation.getZ()) || !PhysicsMath.finite(this.scratchRotation.getW()))
            {
                if (!this.lost)
                {
                    this.lost = true;

                    BBSPhysics.LOGGER.warn("The chain bone '{}' of '{}' left the world at tick {}; it is drawn from its keyframes from here on.", segment.bone, this.form.getDisplayName(), tick);
                }

                this.translation.zero();
                this.orientation.identity();

                cache.write(tick, segment.channel, this.translation, this.orientation, PhysicsCache.SILENT);

                continue;
            }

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

            cache.write(tick, segment.channel, this.translation, this.orientation, authority);
        }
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
    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        boolean jumped = teleport || !this.recorded;
        boolean recorded = false;
        float authority = 1F;

        for (Segment segment : this.segments)
        {
            if (cache.read(tick, segment.channel, this.translation, this.orientation))
            {
                float own = cache.readAuthority(tick, segment.channel);

                this.state.set(segment.bone, this.translation, this.orientation, own, jumped);

                authority = recorded ? Math.min(authority, own) : own;
                recorded = true;
            }
        }

        this.recorded = recorded;

        this.state.setRecorded(recorded);
        this.state.setAuthority(authority, jumped);
    }

    @Override
    public boolean isLost()
    {
        return this.lost;
    }

    @Override
    public void captureFrame(RigUpdate update)
    {
        MatrixCacheEntry entry = update.matrices == null ? null : update.matrices.get(this.formPath);

        if (entry == null || entry.matrix() == null)
        {
            this.baseValid = false;

            return;
        }

        this.base.set(update.actorWorld).mul(entry.matrix()).rotateY(MathUtils.PI);

        this.baseInverse.set(this.base).invert();
        this.baseValid = true;
    }

    @Override
    public void release()
    {
        FormChains.setState(this.form, null);

        for (Joint joint : this.joints)
        {
            JoltRelease.release(joint.constraint());
        }
    }

    private static int layer(boolean collides, boolean kinematic)
    {
        if (!collides)
        {
            return PhysicsLayers.GHOST;
        }

        return kinematic ? PhysicsLayers.BONE : PhysicsLayers.MOVING;
    }

    private record Segment(String bone, String path, int id, Body body, int sub, int channel, boolean collides)
    {}

    private record Pin(String path, int id, Body body, int sub)
    {}

    private record Joint(SwingTwistConstraint constraint, int index, int count)
    {}

    private record Anchor(Body body, int sub)
    {}
}
