package mchorse.bbs_mod.physics.client.scene;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.Quat;
import com.github.stephengold.joltjni.RVec3;
import mchorse.bbs_mod.physics.client.collision.CollisionShapes;
import mchorse.bbs_mod.physics.collision.CollisionKind;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

public class SceneBody
{
    public final int id;

    public final float red;
    public final float green;
    public final float blue;

    public mchorse.bbs_mod.forms.entities.IEntity owner;

    public String path = "";

    public String bone;

    public boolean movable;

    private final List<Shape> shapes = new ArrayList<>(1);

    private int channel = -1;

    private boolean known;

    private boolean lost;

    private final Vector3f previousPosition = new Vector3f();
    private final Vector3f position = new Vector3f();

    private final Quaternionf previousRotation = new Quaternionf();
    private final Quaternionf rotation = new Quaternionf();

    private final RVec3 scratchPosition = new RVec3();
    private final Quat scratchRotation = new Quat();

    private final Vector3f recorded = new Vector3f();
    private final Quaternionf recordedRotation = new Quaternionf();

    public record Shape(CollisionKind kind, Vector3f half, Vector3f offset, Quaternionf rotation, float surface)
    {
        public Shape(CollisionKind kind, Vector3f half, Vector3f offset, Quaternionf rotation)
        {
            this(kind, half, offset, rotation, 0F);
        }
    }

    public SceneBody(int id, float red, float green, float blue)
    {
        this.id = id;
        this.red = red;
        this.green = green;
        this.blue = blue;
    }

    public SceneBody(int id, float halfX, float halfY, float halfZ, float red, float green, float blue)
    {
        this(id, red, green, blue);

        this.addShape(new Shape(CollisionKind.BOX, new Vector3f(halfX, halfY, halfZ), new Vector3f(), new Quaternionf()));
    }

    public void addShape(Shape shape)
    {
        this.shapes.add(shape);
    }

    public void addShapes(List<CollisionShapes.SubShape> subs)
    {
        for (CollisionShapes.SubShape sub : subs)
        {
            this.shapes.add(new Shape(sub.kind(), sub.half(), sub.offset(), sub.rotation(), sub.surface()));
        }
    }

    public List<Shape> getShapes()
    {
        return this.shapes;
    }

    public void setShapes(List<CollisionShapes.SubShape> subs)
    {
        this.shapes.clear();
        this.addShapes(subs);
    }

    public void setChannel(int channel)
    {
        this.channel = channel;
    }

    public boolean isKnown()
    {
        return this.known;
    }

    public void record(BodyInterface bodies, PhysicsCache cache, int tick)
    {
        bodies.getPositionAndRotation(this.id, this.scratchPosition, this.scratchRotation);

        this.recorded.set(this.scratchPosition.x(), this.scratchPosition.y(), this.scratchPosition.z());
        this.recordedRotation.set(this.scratchRotation.getX(), this.scratchRotation.getY(), this.scratchRotation.getZ(), this.scratchRotation.getW());

        this.lost = !finite(this.recorded.x) || !finite(this.recorded.y) || !finite(this.recorded.z)
            || !finite(this.recordedRotation.x) || !finite(this.recordedRotation.y) || !finite(this.recordedRotation.z) || !finite(this.recordedRotation.w);

        cache.write(tick, this.channel, this.recorded, this.recordedRotation, this.lost ? PhysicsCache.SILENT : 1F);
    }

    public boolean isLost()
    {
        return this.lost;
    }

    private static boolean finite(float value)
    {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    public void readCache(PhysicsCache cache, int tick, boolean teleport)
    {
        this.previousPosition.set(this.position);
        this.previousRotation.set(this.rotation);

        boolean had = this.known;

        this.known = cache.read(tick, this.channel, this.position, this.rotation);

        if (this.known && (teleport || !had))
        {
            this.previousPosition.set(this.position);
            this.previousRotation.set(this.rotation);
        }
    }

    public Vector3f getPosition(float transition, Vector3f out)
    {
        return this.previousPosition.lerp(this.position, transition, out);
    }

    public Quaternionf getRotation(float transition, Quaternionf out)
    {
        return this.previousRotation.slerp(this.rotation, transition, out);
    }
}
