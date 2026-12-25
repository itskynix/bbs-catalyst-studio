package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BoxShape;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.Vec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionQuality;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import mchorse.bbs_mod.film.DoorCollision;
import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import mchorse.bbs_mod.physics.engine.KinematicDrive;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import net.minecraft.util.math.Box;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public final class DoorRig implements SceneRig
{
    private final BlockForm form;
    private final String path;
    private final DoorCollision.Leaf[] leaves;
    private final int[] bodies;

    private final Matrix4f frame = new Matrix4f();
    private final Quaternionf frameRotation = new Quaternionf();
    private final Quaternionf turn = new Quaternionf();
    private final Quaternionf rotation = new Quaternionf();
    private final Vector3f axis = new Vector3f();
    private final Vector3f center = new Vector3f();
    private final RVec3 jPosition = new RVec3();
    private final Quat jRotation = new Quat();
    private final KinematicDrive drive = new KinematicDrive();

    private DoorRig(BlockForm form, String path, DoorCollision.Leaf[] leaves, int[] bodies)
    {
        this.form = form;
        this.path = path;
        this.leaves = leaves;
        this.bodies = bodies;
    }

    public static DoorRig build(PhysicsWorld physics, BlockForm form, String path, MatrixCache matrices)
    {
        if (!DoorCollision.isSolid(form))
        {
            return null;
        }

        var entry = matrices.get(path);

        if (entry == null || entry.matrix() == null)
        {
            return null;
        }

        List<DoorCollision.Leaf> found = new ArrayList<>(2);

        DoorCollision.describe(form, found::add);

        if (found.isEmpty())
        {
            return null;
        }

        DoorCollision.Leaf[] leaves = found.toArray(new DoorCollision.Leaf[0]);
        int[] ids = new int[leaves.length];

        for (int i = 0; i < leaves.length; i++)
        {
            Box box = leaves[i].box();
            float x = Math.max(0.01F, (float) (box.maxX - box.minX) * 0.5F);
            float y = Math.max(0.01F, (float) (box.maxY - box.minY) * 0.5F);
            float z = Math.max(0.01F, (float) (box.maxZ - box.minZ) * 0.5F);
            BoxShape shape = new BoxShape(new Vec3(x, y, z), Math.min(0.02F, Math.min(x, Math.min(y, z)) * 0.5F));
            BodyCreationSettings settings = new BodyCreationSettings(shape, new RVec3(), Quat.sIdentity(), EMotionType.Kinematic, PhysicsLayers.BONE);

            settings.setFriction(0.6F);
            settings.setRestitution(0.05F);
            settings.setMotionQuality(EMotionQuality.LinearCast);
            ids[i] = physics.getBodies().createAndAddBody(settings, EActivation.DontActivate);
            JoltRelease.release(settings, shape);

            if (ids[i] == -1)
            {
                throw new IllegalStateException("Jolt could not allocate a door body.");
            }
        }

        return new DoorRig(form, path, leaves, ids);
    }

    @Override
    public Form getForm()
    {
        return this.form;
    }

    @Override
    public void captureFrame(RigUpdate update)
    {
        var entry = update.matrices.get(this.path);

        if (entry == null || entry.matrix() == null)
        {
            throw new IllegalStateException("Missing door frame: " + this.path);
        }

        this.frame.set(update.actorWorld).mul(entry.matrix());
        this.frame.m30((float) (this.frame.m30() - update.scene.getOriginX()));
        this.frame.m31((float) (this.frame.m31() - update.scene.getOriginY()));
        this.frame.m32((float) (this.frame.m32() - update.scene.getOriginZ()));
    }

    @Override
    public void update(RigUpdate update)
    {
        this.drive.setDeltaTime(update.physics.getDeltaTime());
        this.captureFrame(update);

        BodyInterface bodies = update.physics.getBodies();
        float radians = DoorCollision.radians(this.form);

        this.frame.getUnnormalizedRotation(this.frameRotation).normalize();

        for (int i = 0; i < this.leaves.length; i++)
        {
            DoorCollision.Leaf leaf = this.leaves[i];
            Box box = leaf.box();
            int a = leaf.axis();

            this.axis.set(a == 0 ? 1F : 0F, a == 1 ? 1F : 0F, a == 2 ? 1F : 0F);
            this.turn.identity().rotateAxis(leaf.sign() * radians, this.axis);

            this.center.set((float) (box.minX + box.maxX) * 0.5F, (float) (box.minY + box.maxY) * 0.5F, (float) (box.minZ + box.maxZ) * 0.5F)
                .sub(leaf.pivot()).rotate(this.turn).add(leaf.pivot()).add(-0.5F, 0F, -0.5F);

            this.frame.transformPosition(this.center);
            this.rotation.set(this.frameRotation).mul(this.turn);

            this.jPosition.set(this.center.x, this.center.y, this.center.z);
            this.jRotation.set(this.rotation.x, this.rotation.y, this.rotation.z, this.rotation.w);

            if (update.reset)
            {
                this.drive.place(bodies, this.bodies[i], this.jPosition, this.jRotation);
            }
            else
            {
                this.drive.move(bodies, this.bodies[i], this.jPosition, this.jRotation);
            }
        }
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("door/" + this.path);
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("door/" + this.path);
    }
}
