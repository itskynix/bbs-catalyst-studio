package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BodyLockWrite;
import com.github.stephengold.joltjni.MassProperties;
import com.github.stephengold.joltjni.MotionProperties;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EAllowedDofs;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.enumerate.EOverrideMassProperties;
import com.github.stephengold.joltjni.readonly.ConstShape;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;
import mchorse.bbs_mod.physics.client.collision.JoltShapes;
import mchorse.bbs_mod.physics.engine.BodyDrive;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import mchorse.bbs_mod.physics.engine.KinematicDrive;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import mchorse.bbs_mod.physics.engine.SwingWindow;
import mchorse.bbs_mod.physics.forms.FormBody;
import mchorse.bbs_mod.physics.forms.PhysicsBodyState;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class BodyRig implements SceneRig
{
    private RecordedFrame frames;
    private final Matrix4f reference = new Matrix4f();
    private final Form form;
    private final String path;
    private final int bodyId;

    private final int channel;

    private final List<CollisionCollector.Piece> pieces;

    private final List<Matrix4f> builtFrom = new ArrayList<>();

    private final Matrix4f actorWorld = new Matrix4f();
    private final Matrix4f parentFrame = new Matrix4f();
    private final Matrix4f bodyWorld = new Matrix4f();
    private final Matrix4f inverse = new Matrix4f();
    private final Matrix4f local = new Matrix4f();
    private final Vector3f position = new Vector3f();
    private final Quaternionf rotation = new Quaternionf();

    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();

    private final BodyDrive drive = new BodyDrive();

    private final KinematicDrive move = new KinematicDrive();

    private final SwingWindow swing = new SwingWindow();

    private final SceneBody debug;

    private boolean kinematic;

    private boolean misfed;

    private float lastMass;
    private float lastFriction;
    private float lastRestitution;
    private float lastLinearDamping;
    private float lastAngularDamping;
    private float lastGravity;
    private int lastLockMove;
    private int lastLockSpin;

    private int dampedSteps;

    private List<CollisionShapes.SubShape> shapeSubs = List.of();

    private BodyRig(Form form, String path, int bodyId, int channel, List<CollisionCollector.Piece> pieces, boolean kinematic, SceneBody debug, FormBody settings)
    {
        this.form = form;
        this.path = path;
        this.bodyId = bodyId;
        this.channel = channel;
        this.pieces = pieces;
        this.kinematic = kinematic;
        this.debug = debug;

        this.lastMass = settings.mass();
        this.lastFriction = settings.friction();
        this.lastRestitution = settings.restitution();
        this.lastLinearDamping = settings.linearDamping();
        this.lastAngularDamping = settings.angularDamping();
        this.lastGravity = settings.gravity();
        this.lastLockMove = settings.lockMove();
        this.lastLockSpin = settings.lockSpin();
    }

    private static int allowedDofs(FormBody body)
    {
        int dofs = EAllowedDofs.All;

        if ((body.lockMove() & FormBody.AXIS_X) != 0) dofs &= ~EAllowedDofs.TranslationX;
        if ((body.lockMove() & FormBody.AXIS_Y) != 0) dofs &= ~EAllowedDofs.TranslationY;
        if ((body.lockMove() & FormBody.AXIS_Z) != 0) dofs &= ~EAllowedDofs.TranslationZ;
        if ((body.lockSpin() & FormBody.AXIS_X) != 0) dofs &= ~EAllowedDofs.RotationX;
        if ((body.lockSpin() & FormBody.AXIS_Y) != 0) dofs &= ~EAllowedDofs.RotationY;
        if ((body.lockSpin() & FormBody.AXIS_Z) != 0) dofs &= ~EAllowedDofs.RotationZ;

        return dofs;
    }

    public static BodyRig build(PhysicsWorld physics, Form form, String path, MatrixCache matrices, FilmScene scene)
    {
        FormBody body = PhysicsForms.getBody(form);

        List<CollisionCollector.Piece> pieces = CollisionCollector.collectBodyOrBounds(form, path, matrices);
        List<CollisionShapes.SubShape> subs = compose(pieces, path, matrices, new Matrix4f(), new ArrayList<>());

        ConstShape shape = JoltShapes.build(subs);
        boolean ghost = shape == null;

        if (ghost)
        {
            shape = JoltShapes.speck();
        }

        boolean kinematic = PhysicsForms.isKinematic(form);

        BodyCreationSettings settings = new BodyCreationSettings(
            shape,
            new RVec3(0D, 0D, 0D), Quat.sIdentity(),
            kinematic ? EMotionType.Kinematic : EMotionType.Dynamic,
            ghost ? PhysicsLayers.GHOST : PhysicsLayers.MOVING);

        settings.setFriction(body.friction());
        settings.setRestitution(body.restitution());

        settings.setLinearDamping(PhysicsMath.bodyDamping(body.linearDamping(), physics.getCollisionSteps()));
        settings.setAngularDamping(PhysicsMath.bodyDamping(body.angularDamping(), physics.getCollisionSteps()));
        settings.setGravityFactor(body.gravity());
        settings.setAllowedDofs(allowedDofs(body));

        settings.setMotionQuality(EMotionQuality.LinearCast);

        MassProperties mass = new MassProperties().setMass(body.mass());

        settings.setMassPropertiesOverride(mass);
        settings.setOverrideMassProperties(EOverrideMassProperties.CalculateInertia);

        boolean asleep = body.asleep() && !kinematic;
        int id = physics.getBodies().createAndAddBody(settings, asleep ? EActivation.DontActivate : EActivation.Activate);

        JoltRelease.release(settings, shape, mass);

        SceneBody debug = ghost
            ? new SceneBody(id, 0.05F, 0.05F, 0.05F, 1F, 0.25F, 0.25F)
            : new SceneBody(id, 1F, 0.55F, 0.2F);

        if (!ghost)
        {
            debug.addShapes(subs);
        }

        debug.path = path;
        debug.movable = true;
        scene.addDebugBody(debug);

        PhysicsForms.setState(form, new PhysicsBodyState());

        BodyRig rig = new BodyRig(form, path, id, scene.addChannel("body/" + path), ghost ? List.of() : pieces, kinematic, debug, body);

        rig.frames = new RecordedFrame(scene, "body/" + path, PhysicsForms.getState(form).frame);
        rig.shapeSubs = ghost ? List.of() : subs;

        compose(rig.pieces, path, matrices, rig.inverse, rig.builtFrom);

        return rig;
    }

    private static List<CollisionShapes.SubShape> compose(List<CollisionCollector.Piece> pieces, String path, MatrixCache matrices, Matrix4f inverse, List<Matrix4f> frames)
    {
        frames.clear();

        List<CollisionShapes.SubShape> subs = new ArrayList<>();

        if (pieces.isEmpty() || matrices == null)
        {
            return subs;
        }

        MatrixCacheEntry body = matrices.get(path);

        if (body == null || body.matrix() == null)
        {
            return subs;
        }

        inverse.set(body.matrix()).invert();

        for (CollisionCollector.Piece piece : pieces)
        {
            MatrixCacheEntry entry = matrices.get(piece.path());

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            Matrix4f relative = new Matrix4f(inverse).mul(entry.matrix());

            frames.add(relative);

            for (CollisionShapes.SubShape sub : piece.shapes())
            {
                subs.add(CollisionShapes.carry(sub, relative));
            }
        }

        return subs;
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public PoseEvaluation.Kind poseKind()
    {
        return PoseEvaluation.Kind.BODY;
    }

    @Override
    public void update(RigUpdate update)
    {
        this.drive.setDeltaTime(update.physics.getDeltaTime());
        this.move.setDeltaTime(update.physics.getDeltaTime());
        this.swing.setDeltaTime(update.physics.getDeltaTime());

        PhysicsWorld physics = update.physics;
        FilmScene scene = update.scene;
        MatrixCache matrices = update.matrices;
        boolean reset = update.reset;

        this.captureFrame(update);

        BodyInterface bodies = physics.getBodies();

        FormBody body = PhysicsForms.getBody(this.form);
        float authority = PhysicsForms.getAuthority(this.form);

        if (!reset && authority > 0F && scene != null)
        {
            RVec3 at = bodies.getCenterOfMassPosition(this.bodyId);

            if (scene.fieldReleases(at.xx(), at.yy(), at.zz()))
            {
                authority = 0F;
            }
        }

        boolean wanted = authority >= 1F;

        boolean put = reset;

        if (wanted != this.kinematic)
        {
            bodies.setMotionType(this.bodyId, wanted ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.Activate);

            this.kinematic = wanted;

            if (!wanted)
            {
                this.swing.release(bodies, this.bodyId);
            }

            put |= wanted;
        }

        if (this.kinematic)
        {
            this.reshape(bodies, matrices);
        }

        this.applySettings(physics, bodies, body);

        if (!put && !this.kinematic && authority <= 0F)
        {
            return;
        }

        MatrixCacheEntry entry = matrices == null ? null : matrices.get(this.path);

        if (entry == null || entry.matrix() == null)
        {
            this.swing.clear();

            return;
        }

        this.bodyWorld.set(this.actorWorld).mul(entry.matrix());
        this.bodyWorld.getTranslation(this.position);

        this.bodyWorld.getUnnormalizedRotation(this.rotation);

        this.scratchPosition.set(
            this.position.x - scene.getOriginX(),
            this.position.y - scene.getOriginY(),
            this.position.z - scene.getOriginZ());
        this.scratchRotation.set(this.rotation.x, this.rotation.y, this.rotation.z, this.rotation.w);

        if (put)
        {
            this.move.place(bodies, this.bodyId, this.scratchPosition, this.scratchRotation);

            this.swing.clear();
            this.swing.push(this.scratchPosition, this.scratchRotation);
        }
        else if (this.kinematic)
        {
            if (this.move.move(bodies, this.bodyId, this.scratchPosition, this.scratchRotation))
            {
                this.swing.clear();
            }

            this.swing.push(this.scratchPosition, this.scratchRotation);
        }
        else
        {
            this.drive(bodies, authority);
        }
    }

    @Override
    public void captureFrame(RigUpdate update)
    {
        this.actorWorld.set(update.actorWorld);
        PhysicsBodyState state = PhysicsForms.getState(this.form);

        if (state != null)
        {
            this.parentFrame.set(state.getWalkParentFrame());
        }
    }

    @Override
    public boolean needsRenderFrame()
    {
        PhysicsBodyState state = PhysicsForms.getState(this.form);
        return state != null && state.isSimulated() && (state.getWeight(0F) > 0F || state.getWeight(1F) > 0F);
    }

    @Override
    public void renderFrame(RigUpdate update)
    {
        this.captureFrame(update);
        PhysicsForms.getState(this.form).frame.render(this.reference.set(this.actorWorld).mul(this.parentFrame));
    }

    private void drive(BodyInterface bodies, float authority)
    {
        if (this.drive.apply(bodies, this.bodyId, this.scratchPosition, this.scratchRotation, PhysicsMath.grip(authority)))
        {
            return;
        }

        if (!this.misfed)
        {
            this.misfed = true;

            BBSPhysics.LOGGER.warn(
                "The drive for the physics body '{}' at '{}' came out unusable — {}, handle {} — so the body falls free instead. The pose it is pulled towards is broken.",
                this.form.getDisplayName(), this.path, this.drive.describe(), authority);
        }
    }

    private void reshape(BodyInterface bodies, MatrixCache matrices)
    {
        if (this.pieces.isEmpty() || matrices == null)
        {
            return;
        }

        List<Matrix4f> frames = new ArrayList<>(this.pieces.size());
        List<CollisionShapes.SubShape> subs = compose(this.pieces, this.path, matrices, this.inverse, frames);

        if (frames.equals(this.builtFrom) || subs.isEmpty())
        {
            return;
        }

        ConstShape shape = JoltShapes.build(subs);

        if (shape == null)
        {
            return;
        }

        bodies.setShape(this.bodyId, shape, false, EActivation.Activate);

        JoltRelease.release(shape);

        this.shapeSubs = subs;
        this.builtFrom.clear();
        this.builtFrom.addAll(frames);
        this.debug.setShapes(subs);

        this.lastMass = Float.NaN;
    }

    private void applySettings(PhysicsWorld physics, BodyInterface bodies, FormBody body)
    {
        float friction = body.friction();

        if (friction != this.lastFriction)
        {
            bodies.setFriction(this.bodyId, friction);

            this.lastFriction = friction;
        }

        float restitution = body.restitution();

        if (restitution != this.lastRestitution)
        {
            bodies.setRestitution(this.bodyId, restitution);

            this.lastRestitution = restitution;
        }

        float mass = body.mass();

        if (mass != this.lastMass || body.lockMove() != this.lastLockMove || body.lockSpin() != this.lastLockSpin)
        {
            this.applyMass(physics, bodies, mass, allowedDofs(body));

            this.lastMass = mass;
            this.lastLockMove = body.lockMove();
            this.lastLockSpin = body.lockSpin();
        }

        float gravity = body.gravity();

        if (gravity != this.lastGravity)
        {
            bodies.setGravityFactor(this.bodyId, gravity);

            this.lastGravity = gravity;
        }

        int steps = physics.getCollisionSteps();

        if (body.linearDamping() != this.lastLinearDamping || body.angularDamping() != this.lastAngularDamping || steps != this.dampedSteps)
        {
            this.applyDamping(physics, body.linearDamping(), body.angularDamping(), steps);

            this.lastLinearDamping = body.linearDamping();
            this.lastAngularDamping = body.angularDamping();
            this.dampedSteps = steps;
        }
    }

    private void applyDamping(PhysicsWorld physics, float linear, float angular, int steps)
    {
        BodyLockWrite lock = new BodyLockWrite(physics.getSystem().getBodyLockInterface(), this.bodyId);

        try
        {
            if (!lock.succeeded())
            {
                return;
            }

            MotionProperties motion = lock.getBody().getMotionProperties();

            if (motion != null)
            {
                motion.setLinearDamping(PhysicsMath.bodyDamping(linear, steps));
                motion.setAngularDamping(PhysicsMath.bodyDamping(angular, steps));
            }
        }
        finally
        {
            lock.releaseLock();
            JoltRelease.release(lock);
        }
    }

    private void applyMass(PhysicsWorld physics, BodyInterface bodies, float mass, int dofs)
    {
        BodyLockWrite lock = new BodyLockWrite(physics.getSystem().getBodyLockInterface(), this.bodyId);

        try
        {
            if (!lock.succeeded())
            {
                return;
            }

            MotionProperties motion = lock.getBody().getMotionProperties();

            ConstShape shape = lock.getBody().getShape();

            try
            {
                if (motion == null || shape == null)
                {
                    return;
                }

                MassProperties properties = shape.getMassProperties();

                properties.scaleToMass(mass);
                motion.setMassProperties(dofs, properties);
                JoltRelease.release(properties);
            }
            finally
            {
                JoltRelease.release(shape);
            }
        }
        finally
        {
            lock.releaseLock();
            JoltRelease.release(lock);
        }
    }

    @Override
    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {
        this.frames.write(cache, tick, this.reference.set(this.actorWorld).mul(this.parentFrame));
        physics.getBodies().getPositionAndRotation(this.bodyId, this.scratchPosition, this.scratchRotation);

        this.rotation.set(this.scratchRotation.getX(), this.scratchRotation.getY(), this.scratchRotation.getZ(), this.scratchRotation.getW());
        this.bodyWorld.translationRotate(
            (float) (this.scratchPosition.xx() + scene.getOriginX()),
            (float) (this.scratchPosition.yy() + scene.getOriginY()),
            (float) (this.scratchPosition.zz() + scene.getOriginZ()),
            this.rotation);

        this.local.set(this.actorWorld).mul(this.parentFrame).invert().mul(this.bodyWorld);

        this.local.getTranslation(this.position);
        this.local.getUnnormalizedRotation(this.rotation);

        cache.write(tick, this.channel, this.position, this.rotation, PhysicsForms.getAuthority(this.form));
    }

    @Override
    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        PhysicsBodyState state = PhysicsForms.getState(this.form);

        if (state == null)
        {
            return;
        }

        this.frames.read(cache, tick, teleport);

        if (cache.read(tick, this.channel, this.position, this.rotation))
        {
            state.set(this.position, this.rotation, cache.readAuthority(tick, this.channel), teleport);
        }
        else
        {
            state.setUnsimulated();
        }
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("body/" + this.path);
        memory.write(this.kinematic);
        memory.keep(this.shapeSubs);
        memory.write(this.builtFrom.size());

        for (Matrix4f frame : this.builtFrom)
        {
            memory.write(frame);
        }

        this.swing.remember(memory);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("body/" + this.path);

        BodyInterface bodies = physics.getBodies();
        boolean kinematic = memory.readBoolean();

        if (kinematic != this.kinematic)
        {
            bodies.setMotionType(this.bodyId, kinematic ? EMotionType.Kinematic : EMotionType.Dynamic, EActivation.DontActivate);
            this.kinematic = kinematic;
        }

        List<CollisionShapes.SubShape> subs = memory.kept();

        if (!subs.equals(this.shapeSubs))
        {
            ConstShape shape = subs.isEmpty() ? JoltShapes.speck() : JoltShapes.build(subs);

            if (shape != null)
            {
                bodies.setShape(this.bodyId, shape, false, EActivation.DontActivate);
                JoltRelease.release(shape);
            }

            this.shapeSubs = subs;

            if (!subs.isEmpty())
            {
                this.debug.setShapes(subs);
            }
        }

        int frames = memory.readInt();

        this.builtFrom.clear();

        for (int i = 0; i < frames; i++)
        {
            this.builtFrom.add(memory.read(new Matrix4f()));
        }

        this.swing.recall(memory);

        this.lastMass = Float.NaN;
        this.lastFriction = Float.NaN;
        this.lastRestitution = Float.NaN;
        this.lastLinearDamping = Float.NaN;
        this.lastAngularDamping = Float.NaN;
        this.lastGravity = Float.NaN;
        this.lastLockMove = -1;
        this.lastLockSpin = -1;
        this.dampedSteps = -1;
    }

    @Override
    public void bake(PhysicsCache cache, int tick, PhysicsBake bake)
    {
        if (cache.read(tick, this.channel, this.position, this.rotation))
        {
            bake.body(this.form, this.path, this.position, this.rotation, cache.readAuthority(tick, this.channel));
        }
    }

    @Override
    public void impulse(PhysicsWorld physics, SceneImpulse push)
    {
        push.apply(physics.getBodies(), this.bodyId);
    }

    @Override
    public boolean isGhost()
    {
        return this.pieces.isEmpty();
    }

    @Override
    public boolean getScenePosition(Vector3f out)
    {
        this.debug.getPosition(1F, out);

        return true;
    }

    public String getPath()
    {
        return this.path;
    }

    public int getBodyId()
    {
        return this.bodyId;
    }

    @Override
    public void release()
    {
        PhysicsForms.setState(this.form, null);
    }
}
