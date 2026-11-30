package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.Body;
import com.github.stephengold.joltjni.BodyCreationSettings;
import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.CollisionGroup;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import com.github.stephengold.joltjni.enumerate.EActivation;
import com.github.stephengold.joltjni.enumerate.EMotionType;
import com.github.stephengold.joltjni.readonly.ConstShape;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCacheEntry;
import mchorse.bbs_mod.physics.client.collision.CollisionCollector;
import mchorse.bbs_mod.physics.client.collision.JoltShapes;
import mchorse.bbs_mod.physics.engine.JoltRelease;
import mchorse.bbs_mod.physics.engine.KinematicDrive;
import mchorse.bbs_mod.physics.engine.PhysicsLayers;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class BoneRig implements SceneRig
{

    private final List<Part> parts = new ArrayList<>();

    private final Matrix4f worldMatrix = new Matrix4f();
    private final Vector3f translation = new Vector3f();
    private final Quaternionf orientation = new Quaternionf();
    private final RVec3 target = new RVec3();
    private final Quat targetRotation = new Quat();

    private final KinematicDrive move = new KinematicDrive();

    private BoneRig()
    {}

    public static BoneRig build(PhysicsWorld physics, Form root, MatrixCache matrices, FilmScene scene, List<CollisionCollector.Piece> pieces, ActorCollisionGroup group)
    {
        if (root == null)
        {
            return null;
        }

        BoneRig rig = new BoneRig();
        BodyInterface bodies = physics.getBodies();

        for (CollisionCollector.Piece piece : pieces)
        {
            MatrixCacheEntry entry = matrices.get(piece.path());

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            ConstShape shape = JoltShapes.build(piece.shapes());

            if (shape == null)
            {
                continue;
            }

            BodyCreationSettings settings = new BodyCreationSettings(shape, new RVec3(0D, 0D, 0D), Quat.sIdentity(), EMotionType.Kinematic, PhysicsLayers.BONE);

            int sub = group.claimBone();
            CollisionGroup collision = group.of(sub);

            settings.setFriction(0.6F);
            settings.setCollisionGroup(collision);

            Body body = bodies.createBody(settings);
            int id = body.getId();

            JoltRelease.release(settings, shape, collision);

            bodies.addBody(id, EActivation.Activate);

            rig.parts.add(new Part(piece.path(), id, body, sub));

            SceneBody debug = new SceneBody(id, 0.3F, 0.7F, 1F);

            debug.addShapes(piece.shapes());
            scene.addDebugBody(debug);
        }

        return rig.parts.isEmpty() ? null : rig;
    }

    @Override
    public void update(RigUpdate update)
    {
        this.move.setDeltaTime(update.physics.getDeltaTime());

        MatrixCache matrices = update.matrices;

        if (this.parts.isEmpty() || matrices == null)
        {
            return;
        }

        FilmScene scene = update.scene;
        Matrix4f actorWorld = update.actorWorld;
        boolean place = update.reset;
        BodyInterface bodies = update.physics.getBodies();

        for (Part part : this.parts)
        {
            MatrixCacheEntry entry = matrices.get(part.path);

            if (entry == null || entry.matrix() == null)
            {
                continue;
            }

            this.worldMatrix.set(actorWorld).mul(entry.matrix());
            this.worldMatrix.getTranslation(this.translation);

            this.worldMatrix.getUnnormalizedRotation(this.orientation);

            this.target.set(
                this.translation.x - scene.getOriginX(),
                this.translation.y - scene.getOriginY(),
                this.translation.z - scene.getOriginZ());
            this.targetRotation.set(this.orientation.x, this.orientation.y, this.orientation.z, this.orientation.w);

            if (place)
            {
                this.move.place(bodies, part.id, this.target, this.targetRotation);
            }
            else
            {
                this.move.move(bodies, part.id, this.target, this.targetRotation);
            }
        }
    }

    @Override
    public void remember(RigMemory memory)
    {
        memory.mark("bones");
    }

    @Override
    public void recall(RigMemory memory, PhysicsWorld physics)
    {
        memory.expect("bones");
    }

    public Part find(String path)
    {
        for (Part part : this.parts)
        {
            if (part.path.equals(path))
            {
                return part;
            }
        }

        return null;
    }

    public record Part(String path, int id, Body body, int sub)
    {}
}
