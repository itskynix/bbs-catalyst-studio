package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.GroupFilterTable;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.SoftBodyMotionProperties;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsMath;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public class ClothProxy
{
    private static final int STRIDE = 2;

    private static final int MAX_SLABS = 128;

    private static final float THICKNESS = 0.01F;

    private static final double PARKED_Y = -1000D;

    private final int columns;
    private final int rows;
    private final int stride;

    private final int[] bodies;

    private final int[] corners;

    private final GroupFilterTable filter;

    private final Vector3f a = new Vector3f();
    private final Vector3f b = new Vector3f();
    private final Vector3f c = new Vector3f();
    private final Vector3f d = new Vector3f();
    private final Vector3f across = new Vector3f();
    private final Vector3f down = new Vector3f();
    private final Vector3f normal = new Vector3f();
    private final Quaternionf rotation = new Quaternionf();

    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();

    private ClothProxy(int columns, int rows, int stride, int[] bodies, int[] corners, GroupFilterTable filter)
    {
        this.columns = columns;
        this.rows = rows;
        this.stride = stride;
        this.bodies = bodies;
        this.corners = corners;
        this.filter = filter;
    }

    public static ClothProxy build(PhysicsWorld physics, int columns, int rows, int group)
    {
        int stride = STRIDE;

        while (stride > 1 && slabCount(columns, rows, stride) <= 0)
        {
            stride -= 1;
        }

        int slabs = slabCount(columns, rows, stride);

        while (slabs > MAX_SLABS)
        {
            stride += 1;
            slabs = slabCount(columns, rows, stride);
        }

        if (slabs <= 0)
        {
            return null;
        }

        GroupFilterTable filter = new GroupFilterTable(2);

        filter.disableCollision(0, 1);

        int[] bodies = new int[slabs];
        int[] corners = new int[slabs * 4];

        BodyInterface bodyInterface = physics.getBodies();
        int down = patches(rows, stride);
        int across = patches(columns, stride);
        int i = 0;

        for (int ri = 0; ri < down; ri++)
        {
            int r = Math.min(ri * stride, rows - 1 - stride);

            for (int ci = 0; ci < across; ci++)
            {
                int c = Math.min(ci * stride, columns - 1 - stride);

                corners[i * 4] = r * columns + c;
                corners[i * 4 + 1] = r * columns + c + stride;
                corners[i * 4 + 2] = (r + stride) * columns + c;
                corners[i * 4 + 3] = (r + stride) * columns + c + stride;

                BoxShape slab = new BoxShape(0.05F, THICKNESS, 0.05F);
                BodyCreationSettings settings = new BodyCreationSettings(
                    slab,
                    new RVec3(0D, PARKED_Y, 0D), Quat.sIdentity(),
                    EMotionType.Kinematic, PhysicsLayers.CLOTH_PROXY);
                CollisionGroup collision = new CollisionGroup(filter, group, 1);

                settings.setCollisionGroup(collision);

                bodies[i] = bodyInterface.createAndAddBody(settings, EActivation.Activate);

                JoltRelease.release(settings, slab, collision);

                i += 1;
            }
        }

        return new ClothProxy(columns, rows, stride, bodies, corners, filter);
    }

    private static int slabCount(int columns, int rows, int stride)
    {
        return patches(columns, stride) * patches(rows, stride);
    }

    private static int patches(int vertices, int stride)
    {
        int cells = vertices - 1;

        return cells < stride ? 0 : (cells + stride - 1) / stride;
    }

    public CollisionGroup sheetGroup(int group)
    {
        return new CollisionGroup(this.filter, group, 0);
    }

    public void update(PhysicsWorld physics, SoftBodyMotionProperties motion)
    {
        BodyInterface bodyInterface = physics.getBodies();

        for (int i = 0; i < this.bodies.length; i++)
        {
            read(motion, this.corners[i * 4], this.a);
            read(motion, this.corners[i * 4 + 1], this.b);
            read(motion, this.corners[i * 4 + 2], this.c);
            read(motion, this.corners[i * 4 + 3], this.d);

            if (!this.a.isFinite() || !this.b.isFinite() || !this.c.isFinite() || !this.d.isFinite())
            {
                this.park(bodyInterface, this.bodies[i]);

                continue;
            }

            this.across.set(this.b).sub(this.a).add(this.d).sub(this.c).mul(0.5F);
            this.down.set(this.c).sub(this.a).add(this.d).sub(this.b).mul(0.5F);
            this.across.cross(this.down, this.normal);

            if (this.normal.lengthSquared() < 1e-12F)
            {
                continue;
            }

            this.normal.normalize();
            this.rotation.identity().rotateTo(0F, 1F, 0F, this.normal.x, this.normal.y, this.normal.z);

            this.scratchPosition.set(
                (this.a.x + this.b.x + this.c.x + this.d.x) / 4F,
                (this.a.y + this.b.y + this.c.y + this.d.y) / 4F,
                (this.a.z + this.b.z + this.c.z + this.d.z) / 4F);
            this.scratchRotation.set(this.rotation.x, this.rotation.y, this.rotation.z, this.rotation.w);

            bodyInterface.setPositionAndRotation(this.bodies[i], this.scratchPosition, this.scratchRotation, EActivation.Activate);
            bodyInterface.setLinearAndAngularVelocity(this.bodies[i], PhysicsMath.ZERO, PhysicsMath.ZERO);
        }
    }

    public void resize(PhysicsWorld physics, float spacingX, float spacingY)
    {
        BoxShape shape = new BoxShape(
            Math.max(this.stride * spacingX / 2F, 0.001F),
            THICKNESS,
            Math.max(this.stride * spacingY / 2F, 0.001F));

        for (int body : this.bodies)
        {
            physics.getBodies().setShape(body, shape, false, EActivation.Activate);
        }

        JoltRelease.release(shape);
    }

    public void release()
    {
        JoltRelease.release(this.filter);
    }

    public int getCount()
    {
        return this.bodies.length;
    }

    private void park(BodyInterface bodyInterface, int body)
    {
        this.scratchPosition.set(0D, PARKED_Y, 0D);
        this.scratchRotation.set(0F, 0F, 0F, 1F);

        bodyInterface.setPositionAndRotation(body, this.scratchPosition, this.scratchRotation, EActivation.DontActivate);
        bodyInterface.setLinearAndAngularVelocity(body, PhysicsMath.ZERO, PhysicsMath.ZERO);
    }

    private static void read(SoftBodyMotionProperties motion, int vertex, Vector3f out)
    {
        Vec3 position = motion.getVertex(vertex).getPosition();

        out.set(position.getX(), position.getY(), position.getZ());
    }
}
