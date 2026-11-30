package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.Face;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SoftBodyCreationSettings;
import com.github.stephengold.joltjni.SoftBodySharedSettings;
import com.github.stephengold.joltjni.SoftBodyMotionProperties;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.Vertex;
import com.github.stephengold.joltjni.VertexAttributes;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EBendType;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.balloon.BalloonForm;
import mchorse.bbs_mod.physics.balloon.BalloonState;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class BalloonRig extends SoftBodyRig
{
    private final BalloonForm balloon;

    private float lastRestitution;
    private float lastGravity;

    private BalloonRig(BalloonForm form, String path, int bodyId, int channel, SoftBodyMotionProperties motion)
    {
        super(form, path, bodyId, channel, form.getVertexCount(), motion);

        this.balloon = form;
        this.lastRestitution = form.restitution.get();
        this.lastGravity = form.gravity.get();
    }

    public static float pressure(float inflation, float radius, float mass)
    {
        return inflation * inflation * 3000F * radius * radius * mass;
    }

    public static BalloonRig build(PhysicsWorld physics, BalloonForm form, String path, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene)
    {
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        Matrix4f formWorld = new Matrix4f(actorWorld).mul(entry.matrix());

        int segments = form.segments.get();
        int rings = form.getRings();
        int count = form.getVertexCount();
        float mass = Math.max(form.mass.get(), 0.001F);

        SoftBodySharedSettings shared = new SoftBodySharedSettings();
        Vector3f point = new Vector3f();

        for (int v = 0; v < count; v++)
        {
            form.spherePoint(v, point);
            formWorld.transformPosition(point);

            Vertex vertex = new Vertex();

            vertex.setPosition(new Vec3(
                (float) (point.x - scene.getOriginX()),
                (float) (point.y - scene.getOriginY()),
                (float) (point.z - scene.getOriginZ())));
            vertex.setInvMass(count / mass);

            shared.addVertex(vertex);
            JoltRelease.release(vertex);
        }

        int south = form.getSouthPole();

        for (int s = 0; s < segments; s++)
        {
            addFace(shared, 0, 1 + (s + 1) % segments, 1 + s);
        }

        for (int r = 0; r < rings - 1; r++)
        {
            for (int s = 0; s < segments; s++)
            {
                int tl = 1 + r * segments + s;
                int tr = 1 + r * segments + (s + 1) % segments;

                addFace(shared, tl, tr + segments, tl + segments);
                addFace(shared, tl, tr, tr + segments);
            }
        }

        for (int s = 0; s < segments; s++)
        {
            addFace(shared, south, 1 + (rings - 1) * segments + s, 1 + (rings - 1) * segments + (s + 1) % segments);
        }

        float compliance = (float) Math.pow(10D, -3D - 5D * form.stiffness.get());

        VertexAttributes attributes = new VertexAttributes(compliance, compliance * 2F, compliance * 10F);

        shared.createConstraints(attributes, 1, EBendType.Distance);
        JoltRelease.release(attributes);

        float around = 2F * (float) Math.PI * form.radius.get() / segments;
        float down = (float) Math.PI * form.radius.get() / (rings + 1);

        shared.optimize();

        SoftBodyCreationSettings settings = new SoftBodyCreationSettings(shared, new RVec3(0D, 0D, 0D), Quat.sIdentity(), PhysicsLayers.CLOTH);
        settings.setVertexRadius(Math.min(around, down) / 4F);

        settings.setUpdatePosition(false);
        settings.setMakeRotationIdentity(true);
        settings.setPressure(pressure(form.inflation.get(), form.radius.get(), mass));
        settings.setGravityFactor(form.gravity.get());
        settings.setLinearDamping(PhysicsMath.softDamping(form.damping.get(), physics.getCollisionSteps(), SoftBodyRig.SOLVER_ITERATIONS));
        settings.setFriction(form.friction.get());
        settings.setRestitution(form.restitution.get());
        settings.setNumIterations(SoftBodyRig.SOLVER_ITERATIONS);

        Body body = physics.getBodies().createSoftBody(settings);

        JoltRelease.release(settings, shared);

        physics.getBodies().addBody(body.getId(), EActivation.Activate);

        form.state = new BalloonState(count);

        return new BalloonRig(form, path, body.getId(), scene.addChannel("balloon/" + path, count * 3 + 1),
            (SoftBodyMotionProperties) body.getMotionProperties());
    }

    private static void addFace(SoftBodySharedSettings shared, int v0, int v1, int v2)
    {
        Face face = new Face();

        face.setVertex(0, v0);
        face.setVertex(1, v1);
        face.setVertex(2, v2);
        shared.addFace(face);
        JoltRelease.release(face);
    }

    @Override
    protected Vector3f restPosition(int i, Vector3f out)
    {
        this.balloon.spherePoint(i, out);

        return out;
    }

    @Override
    protected float getFriction()
    {
        return this.balloon.friction.get();
    }

    @Override
    protected float getDamping()
    {
        return this.balloon.damping.get();
    }

    @Override
    protected void applyOwnSettings(PhysicsWorld physics)
    {
        float restitution = this.balloon.restitution.get();

        if (restitution != this.lastRestitution)
        {
            physics.getBodies().setRestitution(this.bodyId, restitution);

            this.lastRestitution = restitution;
        }

        float gravity = this.balloon.gravity.get();

        if (gravity != this.lastGravity)
        {
            physics.getBodies().setGravityFactor(this.bodyId, gravity);

            this.lastGravity = gravity;
        }
    }

    @Override
    protected void forgetOwnSettings()
    {
        this.lastRestitution = Float.NaN;
        this.lastGravity = Float.NaN;
    }

    @Override
    protected String getKind()
    {
        return "balloon";
    }

    @Override
    protected void publish(float[] vertices, boolean teleport)
    {
        BalloonState state = this.balloon.state;

        if (state != null)
        {
            state.set(vertices, teleport);
        }
    }

    @Override
    protected void publishUnsimulated()
    {
        BalloonState state = this.balloon.state;

        if (state != null)
        {
            state.setUnsimulated();
        }
    }

    @Override
    public void release()
    {
        this.balloon.state = null;
    }
}
