package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Map;

public class ArmBend extends BonePoser
{
    private static final float COVER = 0.8F;
    private static final float CHORD = 0.86F;
    private static final float STRETCH = 1.3F;
    private static final float SHARPEST = MathUtils.toRad(95F);

    private final RigBone arm;
    private final RigBone lower;
    private final Vector3f elbow;
    private final Vector3f palm;
    private final float upper;
    private final float fore;

    private float angle;
    private float stretch = 1F;

    public static ArmBend of(IModel model, String name)
    {
        ArmBend bend = new ArmBend(model, name);

        return bend.lower == null || bend.upper <= 0F || bend.fore <= 0F ? null : bend;
    }

    public static Vector3f palm(IModel model, String name)
    {
        ArmBend bend = new ArmBend(model, name);

        if (bend.arm instanceof ModelGroup group)
        {
            Vector3f palm = bend.palm == null ? HandPoser.palm(group) : bend.palm;

            return palm == null ? null : bend.canonical(bend.skin(bend.lower == null ? bend.arm : bend.lower).transformPosition(new Vector3f(palm)));
        }

        return null;
    }

    private ArmBend(IModel model, String name)
    {
        super(model, Map.of());

        this.arm = model.getBone(name);
        this.lower = this.arm == null ? null : this.lower(this.arm);
        this.elbow = this.lower == null ? new Vector3f() : this.rest(this.lower);
        this.palm = this.lower instanceof ModelGroup group ? HandPoser.palm(group) : null;
        this.upper = this.palm == null ? 0F : this.top() - this.elbow.y;
        this.fore = this.palm == null ? 0F : this.elbow.distance(this.palm);
    }

    private float top()
    {
        float top = this.rest(this.arm).y;

        if (this.arm instanceof ModelGroup group)
        {
            for (ModelCube cube : group.cubes)
            {
                top = Math.max(top, (cube.origin.y + cube.size.y) / 16F);
            }
        }

        return top;
    }

    public void apply()
    {
        this.rotate(this.lower, this.toModel(new Quaternionf().rotateX(this.angle)), 1F);
        this.lower.getBoneTransform().scale.y = this.stretch;
        this.fillJoint(this.arm, this.lower);
    }

    public void place(Matrix4f matrix, Matrix3f normal, Matrix4f slot, Vector3f point, Vector3f base, float weight)
    {
        Matrix4f idle = new Matrix4f(matrix).mul(slot);
        float scale = idle.getScale(new Vector3f()).y;
        float a = this.upper * scale;
        float b = this.fore * scale;
        float required = point.distance(base) * COVER;
        float longer = MathUtils.clamp((required / CHORD - a) / b, 1F, STRETCH);

        b *= longer;

        float nearest = (float) Math.sqrt(a * a + b * b + 2F * a * b * Math.cos(SHARPEST));
        float chord = MathUtils.clamp(required, nearest, (a + b) * CHORD);
        Vector3f direction = new Vector3f(point).sub(base).normalize();
        Vector3f outward = new Vector3f(Math.signum(base.x) * 0.8F, -0.6F, 0F);

        outward.sub(new Vector3f(direction).mul(outward.dot(direction))).normalize();

        float lift = (float) Math.acos(MathUtils.clamp((a * a + chord * chord - b * b) / (2F * a * chord), -1F, 1F));
        Vector3f along = new Vector3f(direction).mul((float) Math.cos(lift)).add(new Vector3f(outward).mul((float) Math.sin(lift)));
        Vector3f forearm = new Vector3f(direction).mul(chord).sub(new Vector3f(along).mul(a)).normalize();
        Vector3f front = new Vector3f(forearm).sub(new Vector3f(along).mul(forearm.dot(along))).normalize();
        Vector3f across = new Vector3f(along).cross(front);
        Quaternionf wanted = new Quaternionf().setFromNormalized(new Matrix3f(across, new Vector3f(along).negate(), new Vector3f(front).negate()));
        Quaternionf turned = idle.getNormalizedRotation(new Quaternionf()).slerp(this.flipped ? wanted.rotateY(MathUtils.PI) : wanted, weight);
        Vector3f to = idle.transformPosition(new Vector3f(this.palm)).lerp(point, weight);

        this.angle = (float) Math.acos(MathUtils.clamp(along.dot(forearm), -1F, 1F)) * weight;
        this.stretch = 1F + (longer - 1F) * weight;
        this.apply();

        Vector3f held = this.skin(this.lower).transformPosition(new Vector3f(this.palm));

        matrix.translation(to).rotate(turned).scale(scale).translate(held.negate()).mul(new Matrix4f(slot).invert());
        normal.set(new Matrix3f().rotation(matrix.getNormalizedRotation(new Quaternionf())));
    }
}
