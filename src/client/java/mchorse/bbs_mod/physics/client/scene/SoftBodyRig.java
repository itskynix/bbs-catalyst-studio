package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Jolt;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SoftBodyMotionProperties;
import com.github.stephengold.joltjni.SoftBodyVertex;
import com.github.stephengold.joltjni.Vec3;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.nio.FloatBuffer;

public abstract class SoftBodyRig implements SceneRig
{
    public static final int SOLVER_ITERATIONS = 10;

    private static final float MAX_PULL_SPEED = 60F;

    protected final Form form;
    protected final String path;
    protected final int bodyId;
    protected final int channel;

    protected final int count;

    protected final SoftBodyMotionProperties motion;
    protected final SoftBodyVertex[] vertices;

    private final float[] record;

    private final FloatBuffer locations;

    private static final RVec3 SCENE_ORIGIN = new RVec3(0D, 0D, 0D);

    protected final Matrix4f formWorld = new Matrix4f();
    private final Matrix4f formWorldInverse = new Matrix4f();

    protected final Vector3f point = new Vector3f();
    protected final Vec3 scratch = new Vec3();

    private final Vector3f recordedCenter = new Vector3f();
    private boolean centered;

    private boolean lost;
    private boolean misfed;

    private float lastFriction = Float.NaN;
    private float lastDamping = Float.NaN;

    private int dampedSteps;

    protected SoftBodyRig(Form form, String path, int bodyId, int channel, int count, SoftBodyMotionProperties motion)
    {
        this.form = form;
        this.path = path;
        this.bodyId = bodyId;
        this.channel = channel;
        this.count = count;
        this.motion = motion;
        this.vertices = motion.getVertices();
        this.record = new float[count * 3 + 1];
        this.locations = Jolt.newDirectFloatBuffer(count * 3);
    }

    protected abstract Vector3f restPosition(int i, Vector3f out);

    protected boolean isHeld(int i)
    {
        return false;
    }

    protected void reseed(SoftBodyVertex vertex, int i)
    {}

    protected abstract float getFriction();

    protected abstract float getDamping();

    protected void applyOwnSettings(PhysicsWorld physics)
    {}

    protected abstract String getKind();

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
        PhysicsWorld physics = update.physics;

        this.captureFrame(update);
        this.applySettings(physics);

        float authority = PhysicsForms.getAuthority(this.form);
        boolean place = update.reset || authority >= 1F;

        for (int i = 0; i < this.count; i++)
        {
            SoftBodyVertex vertex = this.vertices[i];
            boolean stand = place || this.isHeld(i);

            if (!stand && authority <= 0F)
            {
                continue;
            }

            this.restPosition(i, this.point);
            this.formWorld.transformPosition(this.point);

            float x = (float) (this.point.x - update.scene.getOriginX());
            float y = (float) (this.point.y - update.scene.getOriginY());
            float z = (float) (this.point.z - update.scene.getOriginZ());

            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
            {
                if (!this.misfed)
                {
                    this.misfed = true;

                    BBSPhysics.LOGGER.warn(
                        "The drive for the {} '{}' at '{}' came out unusable at vertex {} ({}, {}, {}), so it is left to itself. The pose it is pulled towards is broken.",
                        this.getKind(), this.form.getDisplayName(), this.path, i, x, y, z);
                }

                continue;
            }

            if (stand)
            {
                this.scratch.set(x, y, z);
                vertex.setPosition(this.scratch);
                vertex.setVelocity(PhysicsMath.ZERO);

                if (update.reset)
                {
                    this.reseed(vertex, i);
                }
            }
            else
            {
                Vec3 position = vertex.getPosition();
                Vec3 velocity = vertex.getVelocity();

                float homeX = (x - position.getX()) / physics.getDeltaTime();
                float homeY = (y - position.getY()) / physics.getDeltaTime();
                float homeZ = (z - position.getZ()) / physics.getDeltaTime();
                float homeSpeed = (float) Math.sqrt(homeX * homeX + homeY * homeY + homeZ * homeZ);

                float maxSpeed = MAX_PULL_SPEED * PhysicsWorld.TICK / physics.getDeltaTime();
                if (homeSpeed > maxSpeed)
                {
                    float scale = maxSpeed / homeSpeed;

                    homeX *= scale;
                    homeY *= scale;
                    homeZ *= scale;
                }

                float vx = PhysicsMath.mix(velocity.getX(), homeX, authority);
                float vy = PhysicsMath.mix(velocity.getY(), homeY, authority);
                float vz = PhysicsMath.mix(velocity.getZ(), homeZ, authority);

                if (Float.isFinite(vx) && Float.isFinite(vy) && Float.isFinite(vz))
                {
                    this.scratch.set(vx, vy, vz);
                    vertex.setVelocity(this.scratch);
                }
            }
        }

        physics.getBodies().activateBody(this.bodyId);

        this.afterUpdate(physics);
    }

    protected void afterUpdate(PhysicsWorld physics)
    {}

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark(this.getKind() + "/" + this.path);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect(this.getKind() + "/" + this.path);

        this.lastFriction = Float.NaN;
        this.lastDamping = Float.NaN;
        this.dampedSteps = -1;
        this.forgetOwnSettings();
    }

    protected void forgetOwnSettings()
    {}

    @Override
    public void captureFrame(RigUpdate update)
    {
        MatrixCacheEntry entry = update.matrices == null ? null : update.matrices.get(this.path);

        if (entry == null || entry.matrix() == null)
        {
            return;
        }

        this.formWorld.set(update.actorWorld).mul(entry.matrix());
    }

    private void applySettings(PhysicsWorld physics)
    {
        float friction = this.getFriction();

        if (friction != this.lastFriction)
        {
            physics.getBodies().setFriction(this.bodyId, friction);

            this.lastFriction = friction;
        }

        float damping = this.getDamping();
        int steps = physics.getCollisionSteps();

        if (damping != this.lastDamping || steps != this.dampedSteps)
        {
            this.motion.setLinearDamping(PhysicsMath.softDamping(damping, steps, SOLVER_ITERATIONS));

            this.lastDamping = damping;
            this.dampedSteps = steps;
        }

        this.applyOwnSettings(physics);
    }

    @Override
    public void impulse(PhysicsWorld physics, SceneImpulse push)
    {
        if (PhysicsForms.getAuthority(this.form) >= 1F)
        {
            return;
        }

        boolean pushed = false;

        for (int i = 0; i < this.count; i++)
        {
            if (this.isHeld(i))
            {
                continue;
            }

            SoftBodyVertex vertex = this.vertices[i];
            Vec3 position = vertex.getPosition();

            if (!push.velocityAt(position.getX(), position.getY(), position.getZ(), this.point))
            {
                continue;
            }

            Vec3 velocity = vertex.getVelocity();

            this.scratch.set(
                velocity.getX() + this.point.x,
                velocity.getY() + this.point.y,
                velocity.getZ() + this.point.z);
            vertex.setVelocity(this.scratch);

            pushed = true;
        }

        if (pushed)
        {
            physics.getBodies().activateBody(this.bodyId);
        }
    }

    @Override
    public void record(PhysicsWorld physics, FilmScene scene, PhysicsCache cache, int tick)
    {
        this.locations.rewind();
        this.motion.putVertexLocations(SCENE_ORIGIN, this.locations);

        this.formWorldInverse.set(this.formWorld).invert();

        boolean sound = true;
        double sumX = 0D;
        double sumY = 0D;
        double sumZ = 0D;

        for (int i = 0; i < this.count; i++)
        {
            float x = this.locations.get(i * 3);
            float y = this.locations.get(i * 3 + 1);
            float z = this.locations.get(i * 3 + 2);

            if (!Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z))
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

            this.record[i * 3] = this.point.x;
            this.record[i * 3 + 1] = this.point.y;
            this.record[i * 3 + 2] = this.point.z;
        }

        if (sound)
        {
            this.recordedCenter.set((float) (sumX / this.count), (float) (sumY / this.count), (float) (sumZ / this.count));
            this.centered = true;
        }
        else
        {
            java.util.Arrays.fill(this.record, 0, this.record.length - 1, 0F);
        }

        this.lost = !sound;
        this.record[this.record.length - 1] = sound ? PhysicsForms.getAuthority(this.form) : PhysicsCache.SILENT;

        cache.writeFloats(tick, this.channel, this.record);
    }

    @Override
    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        if (cache.readFloats(tick, this.channel, this.record))
        {
            this.publish(this.record, teleport);
        }
        else
        {
            this.publishUnsimulated();
        }
    }

    protected abstract void publish(float[] vertices, boolean teleport);

    protected abstract void publishUnsimulated();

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
}
