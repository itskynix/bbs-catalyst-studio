package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.data.model.ModelCube;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HandPoser extends BonePoser
{
    private static final float LEAN = MathUtils.toRad(28F);
    private static final float TWIST = MathUtils.toRad(26F);
    private static final float STRAIGHT = 0.995F;
    private static final float PALM = 1F / 16F;
    private static final float ARM = 10F / 16F;
    private static final float FOREARM = 1.2F;
    private static final float SIDE_START = MathUtils.toRad(100F);
    private static final float SIDE_END = MathUtils.toRad(150F);
    private static final float FILLED_ELBOW_BEND = MathUtils.toRad(95F);
    private static final float TUCK = 3F / 16F;
    private static final int STEPS = 10;

    public static void apply(IModel model, Map<String, String> assignments, Vector3f target, float weight, boolean lean)
    {
        if (weight > 0F)
        {
            new HandPoser(model, assignments).pose(target, weight, lean);
        }
    }

    public static float facing(float angle)
    {
        return 1F - HandHold.ease((angle - SIDE_START) / (SIDE_END - SIDE_START));
    }

    public static Vector3f palm(ModelGroup group)
    {
        float[] bounds = {Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};

        collect(group, bounds);

        if (bounds[0] > bounds[3])
        {
            return null;
        }

        return new Vector3f((bounds[0] + bounds[3]) / 32F, bounds[1] / 16F + PALM, (bounds[2] + bounds[5]) / 32F);
    }

    private static void collect(ModelGroup group, float[] bounds)
    {
        for (ModelCube cube : group.cubes)
        {
            for (int i = 0; i < 3; i++)
            {
                float a = cube.origin.get(i);
                float b = a + cube.size.get(i);

                bounds[i] = Math.min(bounds[i], Math.min(a, b));
                bounds[i + 3] = Math.max(bounds[i + 3], Math.max(a, b));
            }
        }

        for (ModelGroup child : group.children)
        {
            if (!contains(child.id.toLowerCase(Locale.ROOT), IGNORED_NAMES))
            {
                collect(child, bounds);
            }
        }
    }

    private HandPoser(IModel model, Map<String, String> assignments)
    {
        super(model, assignments);
    }

    private void pose(Vector3f target, float weight, boolean leans)
    {
        RigBone arm = this.bone(ProceduralBone.RIGHT_ARM);

        if (arm == null)
        {
            return;
        }

        RigBone lower = this.lower(arm);
        Vector3f shoulder = this.rest(arm);
        Vector3f elbow = lower == null ? null : this.rest(lower);
        Vector3f palm = this.palm(arm, lower, shoulder, elbow);
        Vector3f hips = this.hips();
        Vector3f heading = this.canonical(new Vector3f(target).sub(hips));
        float angle = (float) Math.atan2(-heading.x, -heading.z);
        float length = (lower == null ? shoulder.distance(palm) : shoulder.distance(elbow) + elbow.distance(palm)) * STRAIGHT;

        weight *= facing(Math.abs(angle));

        if (leans)
        {
            this.lean(arm, target, hips, heading, angle, length, weight);
        }

        Vector3f from = this.pivot(arm);
        float distance = from.distance(target);

        weight *= HandHold.reach(distance - length);

        if (weight <= 0F || distance < 1.0E-3F)
        {
            return;
        }

        Vector3f direction = this.canonical(new Vector3f(target).sub(from)).normalize();
        float side = this.canonical(new Vector3f(shoulder).sub(hips)).x < 0F ? -1F : 1F;
        Vector3f outward = new Vector3f(side * 0.45F, -1F, 0.4F);

        outward.sub(new Vector3f(direction).mul(outward.dot(direction))).normalize();

        Vector3f axis = new Vector3f(outward).cross(direction).normalize();

        if (lower == null)
        {
            this.rotate(arm, this.turn(shoulder, palm, direction, axis), weight);

            if (distance < length)
            {
                Vector3f back = new Vector3f(from).sub(target).normalize(Math.min(length - distance, TUCK) * weight);

                this.move(arm, new Quaternionf(), new Vector3f(), back);
            }

            return;
        }

        float a = shoulder.distance(elbow);
        float b = elbow.distance(palm);
        float nearest = (float) Math.sqrt(a * a + b * b + 2F * a * b * Math.cos(this.filler(arm) == null ? Math.PI * 0.8D : FILLED_ELBOW_BEND));
        float reach = MathUtils.clamp(distance, nearest, a + b);
        float bend = (float) Math.acos(MathUtils.clamp((a * a + reach * reach - b * b) / (2F * a * reach), -1F, 1F));
        Vector3f upper = new Vector3f(direction).mul((float) Math.cos(bend)).add(new Vector3f(outward).mul((float) Math.sin(bend)));
        Vector3f fore = new Vector3f(direction).mul(reach).sub(new Vector3f(upper).mul(a)).normalize();

        this.rotate(arm, this.turn(shoulder, elbow, upper, axis), weight);
        this.rotate(lower, this.turn(elbow, palm, fore, axis), weight);
        this.fillJoint(arm, lower);
    }

    private Vector3f palm(RigBone arm, RigBone lower, Vector3f shoulder, Vector3f elbow)
    {
        Vector3f palm = (lower == null ? arm : lower) instanceof ModelGroup group ? palm(group) : null;

        if (palm != null && palm.y < (elbow == null ? shoulder : elbow).y - PALM)
        {
            return palm;
        }

        return elbow == null ? new Vector3f(shoulder).sub(0F, ARM, 0F) : new Vector3f(elbow).sub(shoulder).mul(FOREARM).add(elbow);
    }

    private Vector3f hips()
    {
        RigBone right = this.bone(ProceduralBone.RIGHT_LEG);
        RigBone left = this.bone(ProceduralBone.LEFT_LEG);

        return right == null && left == null ? new Vector3f(0F, 0.75F, 0F) : this.hips(right, left);
    }

    private void lean(RigBone arm, Vector3f target, Vector3f hips, Vector3f heading, float angle, float length, float weight)
    {
        Vector3f shoulder = this.pivot(arm);

        if (weight <= 0F || shoulder.distance(target) <= length)
        {
            return;
        }

        float low = 0F;
        float high = 1F;

        if (this.leant(shoulder, hips, heading, angle, 1F).distance(target) <= length)
        {
            for (int i = 0; i < STEPS; i++)
            {
                float middle = (low + high) * 0.5F;

                if (this.leant(shoulder, hips, heading, angle, middle).distance(target) <= length)
                {
                    high = middle;
                }
                else
                {
                    low = middle;
                }
            }
        }

        float beyond = this.leant(shoulder, hips, heading, angle, high).distance(target) - length;
        float amount = high * weight * HandHold.reach(beyond);

        if (amount <= 0F)
        {
            return;
        }

        RigBone head = this.bone(ProceduralBone.HEAD);
        List<RigBone> upper = present(this.bone(ProceduralBone.TORSO), head, arm, this.bone(ProceduralBone.LEFT_ARM));
        RigBone root = common(present(upper.get(0), arm, this.bone(ProceduralBone.RIGHT_LEG), this.bone(ProceduralBone.LEFT_LEG)));
        RigBone spine = common(upper);
        Quaternionf look = head == null ? null : this.skin(head).getNormalizedRotation(new Quaternionf());
        Quaternionf tilt = this.toModel(this.tilt(heading, angle, amount));

        for (RigBone bone : spine != null && spine != root ? List.of(spine) : tops(upper, root))
        {
            this.move(bone, tilt, hips, new Vector3f());
        }

        if (head != null)
        {
            this.rotate(head, look, 1F);
        }
    }

    private Vector3f leant(Vector3f shoulder, Vector3f hips, Vector3f heading, float angle, float amount)
    {
        return this.toModel(this.tilt(heading, angle, amount)).transform(new Vector3f(shoulder).sub(hips)).add(hips);
    }

    private Quaternionf tilt(Vector3f heading, float angle, float amount)
    {
        Vector3f axis = new Vector3f(heading.z, 0F, -heading.x);
        float twist = MathUtils.clamp(angle + TWIST * 0.6F, -TWIST, TWIST);

        if (axis.lengthSquared() < 1.0E-6F)
        {
            return new Quaternionf();
        }

        return new Quaternionf().rotationAxis(LEAN * amount, axis.normalize()).rotateY(twist * amount);
    }

    private Quaternionf turn(Vector3f from, Vector3f to, Vector3f direction, Vector3f axis)
    {
        Vector3f rest = this.canonical(new Vector3f(to).sub(from)).normalize();
        Vector3f hinge = new Vector3f(1F, 0F, 0F).sub(new Vector3f(rest).mul(rest.x)).normalize();

        return this.toModel(frame(direction, axis).mul(frame(rest, hinge).conjugate()));
    }

    private Vector3f canonical(Vector3f vector)
    {
        return this.flipped ? vector.mul(-1F, 1F, -1F) : vector;
    }
}
