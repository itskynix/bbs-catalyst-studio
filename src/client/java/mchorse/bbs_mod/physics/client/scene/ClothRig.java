package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.Face;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SoftBodyCreationSettings;
import com.github.stephengold.joltjni.SoftBodyMotionProperties;
import com.github.stephengold.joltjni.SoftBodySharedSettings;
import com.github.stephengold.joltjni.SoftBodyVertex;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.Vertex;
import com.github.stephengold.joltjni.VertexAttributes;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EBendType;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.cloth.ClothEdge;
import mchorse.bbs_mod.physics.cloth.ClothForm;
import mchorse.bbs_mod.physics.cloth.ClothState;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class ClothRig extends SoftBodyRig
{
    private final ClothForm cloth;

    private final int columns;

    private final boolean[] held;

    private final float freeInvMass;

    private final ClothProxy proxy;

    private ClothRig(ClothForm form, String path, int bodyId, int channel, boolean[] held, float freeInvMass, SoftBodyMotionProperties motion, ClothProxy proxy)
    {
        super(form, path, bodyId, channel, form.getColumns() * form.getRows(), motion);

        this.cloth = form;
        this.columns = form.getColumns();
        this.held = held;
        this.freeInvMass = freeInvMass;
        this.proxy = proxy;
    }

    public static ClothRig build(PhysicsWorld physics, ClothForm form, String path, MatrixCache matrices, Matrix4f actorWorld, FilmScene scene, int group)
    {
        MatrixCacheEntry entry = matrices == null ? null : matrices.get(path);

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        Matrix4f formWorld = new Matrix4f(actorWorld).mul(entry.matrix());

        int columns = form.getColumns();
        int rows = form.getRows();
        ClothEdge edge = form.getEdge();

        boolean[] held = new boolean[columns * rows];

        int free = 0;

        for (int r = 0; r < rows; r++)
        {
            for (int c = 0; c < columns; c++)
            {
                held[r * columns + c] = edge.holds(c, r, columns, rows);

                if (!held[r * columns + c])
                {
                    free += 1;
                }
            }
        }

        float freeInvMass = free == 0 ? 1000F : free / Math.max(form.mass.get(), 0.001F);

        SoftBodySharedSettings shared = new SoftBodySharedSettings();
        Vector3f point = new Vector3f();

        for (int r = 0; r < rows; r++)
        {
            for (int c = 0; c < columns; c++)
            {
                point.set(form.flatX(c), form.flatY(r), 0F);
                formWorld.transformPosition(point);

                Vertex vertex = new Vertex();

                vertex.setPosition(new Vec3(
                    (float) (point.x - scene.getOriginX()),
                    (float) (point.y - scene.getOriginY()),
                    (float) (point.z - scene.getOriginZ())));
                vertex.setInvMass(held[r * columns + c] ? 0F : freeInvMass);

                shared.addVertex(vertex);
                JoltRelease.release(vertex);
            }
        }

        for (int r = 0; r < rows - 1; r++)
        {
            for (int c = 0; c < columns - 1; c++)
            {
                int tl = r * columns + c;
                int bl = tl + columns;

                Face one = new Face();

                one.setVertex(0, tl);
                one.setVertex(1, bl);
                one.setVertex(2, bl + 1);
                shared.addFace(one);
                JoltRelease.release(one);

                Face two = new Face();

                two.setVertex(0, tl);
                two.setVertex(1, bl + 1);
                two.setVertex(2, tl + 1);
                shared.addFace(two);
                JoltRelease.release(two);
            }
        }

        float compliance = (float) Math.pow(10D, -3D - 5D * form.stiffness.get());
        VertexAttributes attributes = new VertexAttributes(compliance, compliance * 2F, compliance * 10F);

        shared.createConstraints(attributes, 1, EBendType.Distance);
        JoltRelease.release(attributes);

        float vertexRadius = Math.min(form.width.get() / (columns - 1), form.height.get() / (rows - 1)) / 4F;
        shared.optimize();

        SoftBodyCreationSettings settings = new SoftBodyCreationSettings(shared, new RVec3(0D, 0D, 0D), Quat.sIdentity(), PhysicsLayers.CLOTH);
        settings.setVertexRadius(vertexRadius);

        settings.setUpdatePosition(false);
        settings.setMakeRotationIdentity(true);
        settings.setLinearDamping(PhysicsMath.softDamping(form.damping.get(), physics.getCollisionSteps(), SoftBodyRig.SOLVER_ITERATIONS));
        settings.setFriction(form.friction.get());

        settings.setNumIterations(SoftBodyRig.SOLVER_ITERATIONS);

        ClothProxy proxy = form.selfCollision.get() ? ClothProxy.build(physics, columns, rows, group) : null;

        CollisionGroup collision = proxy == null ? null : proxy.sheetGroup(group);

        if (collision != null)
        {
            settings.setCollisionGroup(collision);
        }

        Body body = physics.getBodies().createSoftBody(settings);

        JoltRelease.release(settings, shared, collision);

        physics.getBodies().addBody(body.getId(), EActivation.Activate);

        SoftBodyMotionProperties motion = (SoftBodyMotionProperties) body.getMotionProperties();

        if (proxy != null)
        {
            proxy.resize(physics, form.width.get() / (columns - 1), form.height.get() / (rows - 1));
        }

        form.state = new ClothState(columns, rows);

        return new ClothRig(form, path, body.getId(), scene.addChannel("cloth/" + path + "/" + columns + "/" + rows, columns * rows * 3 + 1), held, freeInvMass, motion, proxy);
    }

    @Override
    protected Vector3f restPosition(int i, Vector3f out)
    {
        return out.set(this.cloth.flatX(i % this.columns), this.cloth.flatY(i / this.columns), 0F);
    }

    @Override
    protected boolean isHeld(int i)
    {
        return this.held[i];
    }

    @Override
    protected void reseed(SoftBodyVertex vertex, int i)
    {
        if (!this.held[i])
        {
            vertex.setInvMass(this.freeInvMass);
        }
    }

    @Override
    protected void afterUpdate(PhysicsWorld physics)
    {
        if (this.proxy != null)
        {
            this.proxy.update(physics, this.motion);
        }
    }

    @Override
    protected float getFriction()
    {
        return this.cloth.friction.get();
    }

    @Override
    protected float getDamping()
    {
        return this.cloth.damping.get();
    }

    @Override
    protected String getKind()
    {
        return "cloth";
    }

    @Override
    protected void publish(float[] vertices, boolean teleport)
    {
        ClothState state = this.cloth.state;

        if (state != null)
        {
            state.set(vertices, teleport);
        }
    }

    @Override
    protected void publishUnsimulated()
    {
        ClothState state = this.cloth.state;

        if (state != null)
        {
            state.setUnsimulated();
        }
    }

    @Override
    public void release()
    {
        this.cloth.state = null;

        if (this.proxy != null)
        {
            this.proxy.release();
        }
    }
}
