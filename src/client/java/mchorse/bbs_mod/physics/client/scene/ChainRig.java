package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.GroupFilterTable;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.PointConstraint;
import com.github.stephengold.joltjni.PointConstraintSettings;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SphereShape;
import com.github.stephengold.joltjni.SwingTwistConstraint;
import com.github.stephengold.joltjni.SwingTwistConstraintSettings;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EConstraintSpace;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.enumerate.EOverrideMassProperties;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.physics.chain.ChainState;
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
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.github.stephengold.joltjni.readonly.ConstShape;

public class ChainRig implements SceneRig
{

    private static final float CONE_DEGREES = 85F;
    private static final float TWIST_DEGREES = 60F;


    public static final int ATTACH_NONE = 0;
    public static final int ATTACH_PIN = 1;
    public static final int ATTACH_BODY = 2;

    public record Attach(int mode, float weight, float x, float y, float z, int bodyId)
    {
        public static final Attach NONE = new Attach(ATTACH_NONE, 0F, 0F, 0F, 0F, -1);
    }

    private final ChainForm form;
    private final String path;

    private final int segments;
    private final float segmentLength;

    private final int[] bodies;

    private final Body[] parts;

    private final int[] channels;
    private final SwingTwistConstraint[] joints;

    private final Body lastBody;

    private final int rootId;
    private final SwingTwistConstraint rootJoint;

    private final int pinId;
    private final PointConstraint pinJoint;

    private final Map<Integer, PointConstraint> targetJoints = new HashMap<>(0);

    private final GroupFilterTable filter;

    private final Matrix4f formWorld = new Matrix4f();
    private final Matrix4f formWorldInverse = new Matrix4f();
    private final Quaternionf formRotation = new Quaternionf();
    private final Vector3f point = new Vector3f();
    private final Vector3f tip = new Vector3f();
    private final Quaternionf currentQuat = new Quaternionf();

    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();
    private final RVec3 currentPosition = new RVec3();
    private final Quat currentRotation = new Quat();
    private final Vec3 linear = new Vec3();

    private final BodyDrive drive = new BodyDrive();

    private final KinematicDrive move = new KinematicDrive();

    private int dampedSteps;

    private final Vector3f recordedCenter = new Vector3f();
    private boolean centered;

    private boolean kinematic;
    private boolean lost;
    private boolean misfed;

    private int attachMode = ATTACH_NONE;
    private int attachBody = -1;

    private float lastFriction;
    private float lastGravity;
    private float lastStiffness = Float.NaN;
    private float lastDamping = Float.NaN;

    private ChainRig(ChainForm form, String path, int[] bodies, Body[] parts, int[] channels, SwingTwistConstraint[] joints, Body lastBody, int rootId, SwingTwistConstraint rootJoint, int pinId, PointConstraint pinJoint, GroupFilterTable filter, boolean kinematic)
    {
        this.form = form;
        this.path = path;
        this.segments = form.segments.get();
        this.segmentLength = form.getSegmentLength();
        this.bodies = bodies;
        this.parts = parts;
        this.channels = channels;
        this.joints = joints;
        this.lastBody = lastBody;
        this.rootId = rootId;
        this.rootJoint = rootJoint;
        this.pinId = pinId;
        this.pinJoint = pinJoint;
        this.filter = filter;
        this.kinematic = kinematic;

        this.lastFriction = form.friction.get();
        this.lastGravity = form.gravity.get();
    }

    public static ChainRig build(PhysicsWorld physics, ChainForm form, String path, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, int group)
    {
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        Matrix4f formWorld = new Matrix4f(actorWorld).mul(entry.matrix());
        Quaternionf formRotation = rotationOf(formWorld);

        int segments = form.segments.get();
        float segmentLength = form.getSegmentLength();
        float radius = Math.min(form.radius.get(), segmentLength * 0.45F);
        float segmentMass = Math.max(form.mass.get(), 0.01F) / segments;
        boolean kinematic = PhysicsForms.isKinematic(form);

        BodyInterface bodies = physics.getBodies();

        GroupFilterTable filter = new GroupFilterTable(segments);

        int[] ids = new int[segments];
        int[] channels = new int[segments];
        Body[] built = new Body[segments];

        CollisionShapes.SubShape capsule = new CollisionShapes.SubShape(
            CollisionKind.CAPSULE,
            new Vector3f(radius, Math.max(segmentLength / 2F - radius, 0.005F), radius),
            new Vector3f(),
            new Quaternionf());

        Vector3f center = new Vector3f();

        for (int i = 0; i < segments; i++)
        {
            center.set(0F, form.restY(i), 0F);
            formWorld.transformPosition(center);

            ConstShape shape = JoltShapes.leaf(capsule);
            BodyCreationSettings settings = new BodyCreationSettings(
                shape,
                new RVec3(
                    center.x - scene.getOriginX(),
                    center.y - scene.getOriginY(),
                    center.z - scene.getOriginZ()),
                new Quat(formRotation.x, formRotation.y, formRotation.z, formRotation.w),
                kinematic ? EMotionType.Kinematic : EMotionType.Dynamic,
                PhysicsLayers.MOVING);

            settings.setFriction(form.friction.get());
            settings.setRestitution(0.05F);
            settings.setGravityFactor(form.gravity.get());
            settings.setAngularDamping(PhysicsMath.bodyDamping(form.damping.get(), physics.getCollisionSteps()));
            settings.setLinearDamping(PhysicsMath.bodyDamping(form.damping.get(), physics.getCollisionSteps()));

            settings.setMotionQuality(EMotionQuality.LinearCast);

            MassProperties mass = new MassProperties().setMass(segmentMass);
            CollisionGroup collision = new CollisionGroup(filter, group, i);

            settings.setMassPropertiesOverride(mass);
            settings.setOverrideMassProperties(EOverrideMassProperties.CalculateInertia);

            settings.setCollisionGroup(collision);

            Body body = bodies.createBody(settings);

            JoltRelease.release(settings, shape, mass, collision);

            bodies.addBody(body.getId(), EActivation.Activate);

            built[i] = body;
            ids[i] = body.getId();
            channels[i] = scene.addChannel("chain/" + path + "/" + i);

            SceneBody debug = new SceneBody(body.getId(), 0.35F, 0.9F, 0.6F);

            debug.addShapes(List.of(capsule));
            scene.addDebugBody(debug);
        }

        Vector3f down = formWorld.transformDirection(new Vector3f(0F, -1F, 0F));

        if (down.lengthSquared() < 1e-12F)
        {
            down.set(0F, -1F, 0F);
        }

        down.normalize();

        Vector3f plane = PhysicsMath.perpendicular(down).negate();
        float stiffness = form.stiffness.get();
        float damping = form.damping.get();

        SwingTwistConstraint[] joints = new SwingTwistConstraint[Math.max(segments - 1, 0)];

        for (int i = 1; i < segments; i++)
        {
            Vector3f at = new Vector3f(0F, -i * segmentLength, 0F);

            formWorld.transformPosition(at);

            joints[i - 1] = cone(physics, built[i - 1], built[i], at, down, plane, scene, stiffness, damping, i, segments);

            filter.disableCollision(i - 1, i);
        }

        int rootId = -1;
        SwingTwistConstraint rootJoint = null;

        if (form.heldStart.get())
        {
            Vector3f at = new Vector3f(0F, 0F, 0F);

            formWorld.transformPosition(at);

            SphereShape speck = new SphereShape(0.02F);
            BodyCreationSettings settings = new BodyCreationSettings(
                speck,
                new RVec3(at.x - scene.getOriginX(), at.y - scene.getOriginY(), at.z - scene.getOriginZ()),
                new Quat(formRotation.x, formRotation.y, formRotation.z, formRotation.w),
                EMotionType.Kinematic,
                PhysicsLayers.GHOST);

            Body root = bodies.createBody(settings);

            JoltRelease.release(settings, speck);

            bodies.addBody(root.getId(), EActivation.Activate);

            rootId = root.getId();
            rootJoint = cone(physics, root, built[0], at, down, plane, scene, stiffness, damping, 0, segments);
        }

        Vector3f tipRest = new Vector3f(0F, -segments * segmentLength, 0F);

        formWorld.transformPosition(tipRest);

        SphereShape pinSpeck = new SphereShape(0.02F);
        BodyCreationSettings pinSettings = new BodyCreationSettings(
            pinSpeck,
            new RVec3(tipRest.x - scene.getOriginX(), tipRest.y - scene.getOriginY(), tipRest.z - scene.getOriginZ()),
            Quat.sIdentity(),
            EMotionType.Kinematic,
            PhysicsLayers.GHOST);

        Body pin = bodies.createBody(pinSettings);

        JoltRelease.release(pinSettings, pinSpeck);

        bodies.addBody(pin.getId(), EActivation.Activate);

        PointConstraintSettings pinJointSettings = new PointConstraintSettings();

        pinJointSettings.setSpace(EConstraintSpace.LocalToBodyCom);
        pinJointSettings.setPoint1(new RVec3(0D, -segmentLength / 2D, 0D));
        pinJointSettings.setPoint2(new RVec3(0D, 0D, 0D));

        PointConstraint pinJoint = (PointConstraint) pinJointSettings.create(built[segments - 1], pin);

        pinJoint.setEnabled(false);
        physics.getSystem().addConstraint(pinJoint);
        JoltRelease.release(pinJointSettings);

        form.state = new ChainState(segments);

        return new ChainRig(form, path, ids, built, channels, joints, built[segments - 1], rootId, rootJoint, pin.getId(), pinJoint, filter, kinematic);
    }

    private static SwingTwistConstraint cone(PhysicsWorld physics, Body parent, Body child, Vector3f at, Vector3f down, Vector3f plane, FilmScene scene, float stiffness, float damping, int index, int count)
    {
        SwingTwistConstraintSettings settings = new SwingTwistConstraintSettings();

        RVec3 point = new RVec3(
            at.x - scene.getOriginX(),
            at.y - scene.getOriginY(),
            at.z - scene.getOriginZ());

        settings.setPosition1(point);
        settings.setPosition2(point);
        settings.setTwistAxis1(new Vec3(down.x, down.y, down.z));
        settings.setTwistAxis2(new Vec3(down.x, down.y, down.z));
        settings.setPlaneAxis1(new Vec3(plane.x, plane.y, plane.z));
        settings.setPlaneAxis2(new Vec3(plane.x, plane.y, plane.z));
        settings.setNormalHalfConeAngle((float) Math.toRadians(CONE_DEGREES));
        settings.setPlaneHalfConeAngle((float) Math.toRadians(CONE_DEGREES));
        settings.setTwistMinAngle((float) Math.toRadians(-TWIST_DEGREES));
        settings.setTwistMaxAngle((float) Math.toRadians(TWIST_DEGREES));

        SwingTwistConstraint constraint = (SwingTwistConstraint) settings.create(parent, child);

        physics.getSystem().addConstraint(constraint);
        JoltRelease.release(settings);

        PhysicsJoints.tune(constraint, stiffness, damping, index, count);

        return constraint;
    }

    public void linkTargets(PhysicsWorld physics, Map<Integer, Body> candidates)
    {
        for (Map.Entry<Integer, Body> candidate : candidates.entrySet())
        {
            PointConstraintSettings settings = new PointConstraintSettings();

            settings.setSpace(EConstraintSpace.LocalToBodyCom);
            settings.setPoint1(new RVec3(0D, -this.segmentLength / 2D, 0D));
            settings.setPoint2(new RVec3(0D, 0D, 0D));

            PointConstraint constraint = (PointConstraint) settings.create(this.lastBody, candidate.getValue());

            constraint.setEnabled(false);
            physics.getSystem().addConstraint(constraint);
            JoltRelease.release(settings);

            this.targetJoints.put(candidate.getKey(), constraint);
        }
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public PoseEvaluation.Kind poseKind()
    {
        return PoseEvaluation.Kind.FORM;
    }

    @Override
    public void update(RigUpdate update)
    {
        this.drive.setDeltaTime(update.physics.getDeltaTime());
        this.move.setDeltaTime(update.physics.getDeltaTime());

        PhysicsWorld physics = update.physics;
        FilmScene scene = update.scene;
        boolean reset = update.reset;
        this.captureFrame(update);
        Attach attach = scene.resolveAttach(this.form);

        BodyInterface bodies = physics.getBodies();

        this.applySettings(physics);

        float authority = PhysicsForms.getAuthority(this.form);
        boolean wanted = authority >= 1F;

        if (this.rootId != -1)
        {
            this.point.set(0F, 0F, 0F);
            this.formWorld.transformPosition(this.point);

            if (this.placeable(this.point))
            {
                this.scratchPosition.set(
                    this.point.x - scene.getOriginX(),
                    this.point.y - scene.getOriginY(),
                    this.point.z - scene.getOriginZ());
                this.scratchRotation.set(this.formRotation.x, this.formRotation.y, this.formRotation.z, this.formRotation.w);

                if (reset)
                {
                    this.move.place(bodies, this.rootId, this.scratchPosition, this.scratchRotation);
                }
                else
                {
                    this.move.move(bodies, this.rootId, this.scratchPosition, this.scratchRotation);
                }
            }
        }

        boolean put = reset;

        if (wanted != this.kinematic)
        {
            this.kinematic = wanted;

            for (int id : this.bodies)
            {
                bodies.setMotionType(id, wanted ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.Activate);
            }

            put |= wanted;
        }

        for (int i = 0; i < this.segments; i++)
        {
            this.point.set(0F, this.form.restY(i), 0F);
            this.formWorld.transformPosition(this.point);

            if (!this.placeable(this.point))
            {
                continue;
            }

            this.scratchPosition.set(
                this.point.x - scene.getOriginX(),
                this.point.y - scene.getOriginY(),
                this.point.z - scene.getOriginZ());
            this.scratchRotation.set(this.formRotation.x, this.formRotation.y, this.formRotation.z, this.formRotation.w);

            if (put)
            {
                this.move.place(bodies, this.bodies[i], this.scratchPosition, this.scratchRotation);
            }
            else if (wanted)
            {
                this.move.move(bodies, this.bodies[i], this.scratchPosition, this.scratchRotation);
            }
            else if (authority > 0F)
            {
                this.drive(bodies, i, authority);
            }
        }

        this.applyAttach(physics, scene, reset ? Attach.NONE : attach);
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("chain/" + this.path);
        memory.write(this.kinematic);
        memory.write(this.attachMode);
        memory.write(this.attachBody);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("chain/" + this.path);

        BodyInterface bodies = physics.getBodies();
        boolean kinematic = memory.readBoolean();

        if (kinematic != this.kinematic)
        {
            for (int id : this.bodies)
            {
                bodies.setMotionType(id, kinematic ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.DontActivate);
            }

            this.kinematic = kinematic;
        }

        this.attachMode = memory.readInt();
        this.attachBody = memory.readInt();

        this.pinJoint.setEnabled(this.attachMode == ATTACH_PIN);

        for (Map.Entry<Integer, PointConstraint> entry : this.targetJoints.entrySet())
        {
            entry.getValue().setEnabled(this.attachMode == ATTACH_BODY && entry.getKey() == this.attachBody);
        }

        this.lastFriction = Float.NaN;
        this.lastGravity = Float.NaN;
        this.lastStiffness = Float.NaN;
        this.lastDamping = Float.NaN;
        this.dampedSteps = -1;
    }

    private boolean placeable(Vector3f target)
    {
        if (Float.isFinite(target.x) && Float.isFinite(target.y) && Float.isFinite(target.z))
        {
            return true;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The drive for the chain '{}' at '{}' came out unusable ({}, {}, {}), so the strand is left to itself. The pose it is pulled towards is broken.",
                this.form.getDisplayName(), this.path, target.x, target.y, target.z);
        }

        return false;
    }

    private void drive(BodyInterface bodies, int i, float authority)
    {
        int id = this.bodies[i];

        if (this.drive.apply(bodies, id, this.scratchPosition, this.formRotation, authority))
        {
            return;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The drive for segment {} of the chain '{}' came out unusable — {} — so the segment falls free instead.",
                i, this.form.getDisplayName(), this.drive.describe());
        }
    }

    @Override
    public void captureFrame(RigUpdate update)
    {
        MatrixCacheEntry entry = update.matrices == null ? null : update.matrices.get(this.path);

        if (entry != null && entry.matrix() != null)
        {
            this.formWorld.set(update.actorWorld).mul(entry.matrix());
            this.formRotation.set(rotationOf(this.formWorld));
        }
    }

    private void applyAttach(PhysicsWorld physics, FilmScene scene, Attach attach)
    {
        BodyInterface bodies = physics.getBodies();

        int mode = attach.mode();

        if (mode != ATTACH_NONE && attach.weight() <= 0F)
        {
            mode = ATTACH_NONE;
        }

        int body = mode == ATTACH_BODY ? attach.bodyId() : -1;

        if (mode == ATTACH_BODY && !this.targetJoints.containsKey(body))
        {
            mode = ATTACH_NONE;
        }

        if (this.attachMode == ATTACH_PIN && mode != ATTACH_PIN)
        {
            this.pinJoint.setEnabled(false);
        }

        if (this.attachMode == ATTACH_BODY && (mode != ATTACH_BODY || body != this.attachBody))
        {
            PointConstraint old = this.targetJoints.get(this.attachBody);

            if (old != null)
            {
                old.setEnabled(false);
            }
        }

        if (mode == ATTACH_NONE)
        {
            this.attachMode = ATTACH_NONE;
            this.attachBody = -1;

            return;
        }

        this.tipEnd(bodies, this.tip);

        if (mode == ATTACH_PIN)
        {
            float weight = Math.min(attach.weight(), 1F);

            float x = this.tip.x + (attach.x() - this.tip.x) * weight;
            float y = this.tip.y + (attach.y() - this.tip.y) * weight;
            float z = this.tip.z + (attach.z() - this.tip.z) * weight;

            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
            {
                return;
            }

            this.scratchPosition.set(x, y, z);

            if (this.attachMode != ATTACH_PIN)
            {
                bodies.setPositionAndRotation(this.pinId, this.scratchPosition, Quat.sIdentity(), EActivation.Activate);
                bodies.setLinearAndAngularVelocity(this.pinId, PhysicsMath.ZERO, PhysicsMath.ZERO);

                this.pinJoint.setEnabled(true);
            }
            else
            {
                this.move.move(bodies, this.pinId, this.scratchPosition, Quat.sIdentity());
            }

            bodies.activateBody(this.bodies[this.segments - 1]);

            this.attachMode = ATTACH_PIN;
            this.attachBody = -1;

            return;
        }

        if (this.attachMode != ATTACH_BODY || body != this.attachBody)
        {
            this.targetJoints.get(body).setEnabled(true);

            bodies.activateBody(this.bodies[this.segments - 1]);
            bodies.activateBody(body);
        }

        this.attachMode = ATTACH_BODY;
        this.attachBody = body;
    }

    private void tipEnd(BodyInterface bodies, Vector3f out)
    {
        bodies.getPositionAndRotation(this.bodies[this.segments - 1], this.currentPosition, this.currentRotation);

        this.currentQuat.set(this.currentRotation.getX(), this.currentRotation.getY(), this.currentRotation.getZ(), this.currentRotation.getW());

        if (this.currentQuat.lengthSquared() < 1e-6F)
        {
            this.currentQuat.identity();
        }

        out.set(0F, -this.segmentLength / 2F, 0F);
        this.currentQuat.transform(out);
        out.add((float) this.currentPosition.xx(), (float) this.currentPosition.yy(), (float) this.currentPosition.zz());
    }

    @Override
    public void impulse(PhysicsWorld physics, SceneImpulse push)
    {
        if (PhysicsForms.getAuthority(this.form) >= 1F)
        {
            return;
        }

        BodyInterface bodies = physics.getBodies();
        boolean pushed = false;

        for (int id : this.bodies)
        {
            bodies.getPositionAndRotation(id, this.currentPosition, this.currentRotation);

            if (!push.velocityAt((float) this.currentPosition.xx(), (float) this.currentPosition.yy(), (float) this.currentPosition.zz(), this.point))
            {
                continue;
            }

            Vec3 velocity = bodies.getLinearVelocity(id);

            this.linear.set(velocity.getX() + this.point.x, velocity.getY() + this.point.y, velocity.getZ() + this.point.z);

            if (PhysicsMath.finite(this.linear))
            {
                bodies.setLinearVelocity(id, this.linear);
                bodies.activateBody(id);

                pushed = true;
            }
        }

        if (pushed)
        {
            bodies.activateBody(this.bodies[0]);
        }
    }

    private void applySettings(PhysicsWorld physics)
    {
        BodyInterface bodies = physics.getBodies();

        float friction = this.form.friction.get();

        if (friction != this.lastFriction)
        {
            for (int id : this.bodies)
            {
                bodies.setFriction(id, friction);
            }

            this.lastFriction = friction;
        }

        float gravity = this.form.gravity.get();

        if (gravity != this.lastGravity)
        {
            for (int id : this.bodies)
            {
                bodies.setGravityFactor(id, gravity);
            }

            this.lastGravity = gravity;
        }

        float stiffness = this.form.stiffness.get();
        float damping = this.form.damping.get();
        int steps = physics.getCollisionSteps();

        if (stiffness != this.lastStiffness || damping != this.lastDamping)
        {
            for (int i = 0; i < this.joints.length; i++)
            {
                PhysicsJoints.tune(this.joints[i], stiffness, damping, i + 1, this.segments);
            }

            if (this.rootJoint != null)
            {
                PhysicsJoints.tune(this.rootJoint, stiffness, damping, 0, this.segments);
            }
        }

        if (damping != this.lastDamping || steps != this.dampedSteps)
        {
            float rate = PhysicsMath.bodyDamping(damping, steps);

            for (Body part : this.parts)
            {
                part.getMotionProperties().setLinearDamping(rate);
                part.getMotionProperties().setAngularDamping(rate);
            }

            this.dampedSteps = steps;
        }

        this.lastStiffness = stiffness;
        this.lastDamping = damping;
    }

    @Override
    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {
        BodyInterface bodies = physics.getBodies();

        this.formWorldInverse.set(this.formWorld).invert();

        Quaternionf inverseRotation = rotationOf(this.formWorld).conjugate();

        float authority = PhysicsForms.getAuthority(this.form);

        boolean sound = true;
        double sumX = 0D;
        double sumY = 0D;
        double sumZ = 0D;

        for (int i = 0; i < this.segments; i++)
        {
            bodies.getPositionAndRotation(this.bodies[i], this.currentPosition, this.currentRotation);

            float x = (float) this.currentPosition.xx();
            float y = (float) this.currentPosition.yy();
            float z = (float) this.currentPosition.zz();
            float qx = this.currentRotation.getX();
            float qy = this.currentRotation.getY();
            float qz = this.currentRotation.getZ();
            float qw = this.currentRotation.getW();

            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)
                || !Float.isFinite(qx) || !Float.isFinite(qy) || !Float.isFinite(qz) || !Float.isFinite(qw))
            {
                sound = false;

                break;
            }

            sumX += x;
            sumY += y;
            sumZ += z;

            this.point.set(
                (float) (x + scene.getOriginX()),
                (float) (y + scene.getOriginY()),
                (float) (z + scene.getOriginZ()));
            this.formWorldInverse.transformPosition(this.point);

            this.currentQuat.set(qx, qy, qz, qw);
            inverseRotation.mul(this.currentQuat, this.currentQuat);

            cache.write(tick, this.channels[i], this.point, this.currentQuat, authority);
        }

        if (sound)
        {
            this.recordedCenter.set((float) (sumX / this.segments), (float) (sumY / this.segments), (float) (sumZ / this.segments));
            this.centered = true;
        }
        else
        {
            this.point.zero();
            this.currentQuat.identity();

            for (int i = 0; i < this.segments; i++)
            {
                cache.write(tick, this.channels[i], this.point, this.currentQuat, PhysicsCache.SILENT);
            }
        }

        this.lost = !sound;
    }

    @Override
    public boolean isLost()
    {
        return this.lost;
    }

    @Override
    public boolean getScenePosition(Vector3f out)
    {
        if (this.centered)
        {
            out.set(this.recordedCenter);
        }

        return this.centered;
    }

    @Override
    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        ChainState state = this.form.state;

        if (state == null)
        {
            return;
        }

        state.roll();

        for (int i = 0; i < this.segments; i++)
        {
            if (!cache.read(tick, this.channels[i], this.point, this.currentQuat) || cache.readAuthority(tick, this.channels[i]) == PhysicsCache.SILENT)
            {
                state.setUnsimulated();

                return;
            }

            state.stage(i, this.point, this.currentQuat);
        }

        state.push(teleport);
    }

    @Override
    public void release()
    {
        this.form.state = null;

        JoltRelease.release((Object[]) this.joints);
        JoltRelease.release(this.rootJoint, this.pinJoint, this.filter);
        JoltRelease.release(this.targetJoints.values().toArray());
    }

    private static Quaternionf rotationOf(Matrix4f matrix)
    {
        Quaternionf rotation = matrix.getUnnormalizedRotation(new Quaternionf());

        if (!Float.isFinite(rotation.x) || !Float.isFinite(rotation.y) || !Float.isFinite(rotation.z) || !Float.isFinite(rotation.w)
            || rotation.lengthSquared() < 1e-12F)
        {
            return rotation.identity();
        }

        return rotation.normalize();
    }

}
