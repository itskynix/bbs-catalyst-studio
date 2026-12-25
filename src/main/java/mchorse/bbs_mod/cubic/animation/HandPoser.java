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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class HandPoser extends BonePoser
{
    private static final float LEAN = MathUtils.toRad(28F);
    private static final float BOW = MathUtils.toRad(68F);
    private static final float BOW_SPARE = 0.5F;
    private static final float TWIST = MathUtils.toRad(26F);
    static final float PALM = 1F / 16F;
    private static final float SIDE_START = MathUtils.toRad(100F);
    private static final float SIDE_END = MathUtils.toRad(150F);
    private static final int STEPS = 10;
    private static final float PUSH_LEAN = MathUtils.toRad(24F);
    private static final float CROUCH = 0.24F;
    private static final float STIFF_CROUCH = 0.18F;
    private static final float HEEL = 0.08F;
    private static final float FOOT_AHEAD = 0.12F;
    private static final float LIFT_BOW = MathUtils.toRad(80F);

    public static void apply(IModel model, Map<String, String> assignments, Vector3f target, float weight, boolean lean)
    {
        if (weight > 0F)
        {
            new HandPoser(model, assignments).pose(target, weight, null, 0F, lean, false);
        }
    }

    public static void apply(IModel model, Map<String, String> assignments, Vector3f right, float rightWeight, Vector3f left, float leftWeight, boolean lean, boolean inside)
    {
        if (rightWeight > 0F || leftWeight > 0F)
        {
            new HandPoser(model, assignments).pose(rightWeight > 0F ? right : null, rightWeight, leftWeight > 0F ? left : null, leftWeight, lean, inside);
        }
    }

    public static void push(IModel model, Map<String, String> assignments, Vector3f right, float rightWeight, Vector3f left, float leftWeight, float strain)
    {
        if (rightWeight > 0F || leftWeight > 0F)
        {
            HandPoser poser = new HandPoser(model, assignments);

            poser.strain = strain;
            poser.pose(rightWeight > 0F ? right : null, rightWeight, leftWeight > 0F ? left : null, leftWeight, true, false);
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

    private float strain = Float.NaN;

    private HandPoser(IModel model, Map<String, String> assignments)
    {
        super(model, assignments);
    }

    private void pose(Vector3f right, float rightWeight, Vector3f left, float leftWeight, boolean leans, boolean inside)
    {
        List<Reaching> hands = new ArrayList<>();

        this.add(hands, ProceduralBone.RIGHT_ARM, right, rightWeight);
        this.add(hands, ProceduralBone.LEFT_ARM, left, leftWeight);

        if (hands.isEmpty())
        {
            return;
        }

        Vector3f hips = this.hips();
        Vector3f middle = new Vector3f();
        float strongest = 0F;

        for (Reaching hand : hands)
        {
            middle.add(new Vector3f(hand.target).mul(1F / hands.size()));
            strongest = Math.max(strongest, hand.weight);
        }

        Vector3f heading = this.canonical(middle.sub(hips));
        float angle = (float) Math.atan2(-heading.x, -heading.z);
        float facing = facing(Math.abs(angle));

        if (!Float.isNaN(this.strain))
        {
            Lean lean = new Lean(hips, heading, 0F, 0F, LIFT_BOW);

            this.tilt(hands, lean, this.closest(hands, lean, this.strain * PUSH_LEAN / LIFT_BOW) * strongest * facing);
            this.crouch(hands, strongest * facing);
        }
        else if (leans)
        {
            float twist = hands.size() > 1 ? 0F : right != null ? TWIST * 0.6F : -TWIST * 0.6F;

            this.lean(hands, new Lean(hips, heading, angle, twist, inside ? BOW : LEAN), strongest * facing, inside ? BOW_SPARE : 0F);
        }

        for (Reaching hand : hands)
        {
            float distance = this.pivot(hand.arm).distance(hand.target);
            float weight = hand.weight * facing * HandHold.reach(distance - hand.length - (inside ? BOW_SPARE : 0F));

            if (weight <= 0F || distance < 1.0E-3F)
            {
                continue;
            }

            float side = this.canonical(this.rest(hand.arm).sub(hips)).x < 0F ? -1F : 1F;
            Vector3f pole = inside ? new Vector3f(side, 0.1F, 0.5F) : new Vector3f(side * 0.45F, -1F, 0.4F);

            this.reach(hand.arm, hand.target, this.canonical(pole), weight);
        }
    }

    private void add(List<Reaching> hands, ProceduralBone bone, Vector3f target, float weight)
    {
        RigBone arm = target == null ? null : this.bone(bone);

        if (arm == null)
        {
            return;
        }

        hands.add(new Reaching(arm, target, weight, this.length(arm)));
    }

    private float beyond(List<Reaching> hands, Lean lean, float amount)
    {
        float beyond = -Float.MAX_VALUE;

        for (Reaching hand : hands)
        {
            beyond = Math.max(beyond, this.leant(this.pivot(hand.arm), lean, amount).distance(hand.target) - hand.length);
        }

        return beyond;
    }

    private void lean(List<Reaching> hands, Lean lean, float weight, float spare)
    {
        if (weight <= 0F || this.beyond(hands, lean, 0F) <= 0F)
        {
            return;
        }

        float high = this.closest(hands, lean, 0F);
        float amount = high * weight * HandHold.reach(this.beyond(hands, lean, high) - spare);

        if (amount > 0F)
        {
            this.tilt(hands, lean, amount);
        }
    }

    private void crouch(List<Reaching> hands, float weight)
    {
        List<RigBone> legs = present(this.bone(ProceduralBone.RIGHT_LEG), this.bone(ProceduralBone.LEFT_LEG));
        List<Vector3f> feet = new ArrayList<>();
        float down = 0F;
        float limit = CROUCH;

        for (Reaching hand : hands)
        {
            down = Math.max(down, this.pivot(hand.arm).distance(hand.target) - hand.length);
        }

        for (RigBone leg : legs)
        {
            RigBone lower = this.lower(leg);

            feet.add(this.skin(lower == null ? leg : lower).transformPosition(this.palm(leg, lower, this.rest(leg), lower == null ? null : this.rest(lower))));
            limit = lower == null ? Math.min(limit, STIFF_CROUCH) : limit;
        }

        down = Math.min(down, limit) * weight;

        if (down <= 1.0E-4F || legs.isEmpty())
        {
            return;
        }

        for (RigBone bone : tops(this.whole(), null))
        {
            this.move(bone, new Quaternionf(), new Vector3f(), new Vector3f(0F, -down, 0F));
        }

        for (int i = 0; i < legs.size(); i++)
        {
            RigBone leg = legs.get(i);
            RigBone lower = this.lower(leg);
            Vector3f foot = feet.get(i).add(0F, HEEL * down / CROUCH, 0F);
            float side = this.sideOf(leg, this.hips());

            if (lower != null)
            {
                Vector3f away = this.canonical(new Vector3f(foot).sub(this.pivot(leg)));
                float folded = this.folded(leg, lower);
                float ahead = (float) Math.sqrt(Math.max(folded * folded - away.x * away.x - away.y * away.y, 0F));

                foot.add(this.canonical(new Vector3f(0F, 0F, MathUtils.clamp(-ahead - away.z, -FOOT_AHEAD, 0F))));
            }

            this.step(leg, foot, this.canonical(new Vector3f(side * 0.25F, 0F, -1F)), 1F);
        }
    }

    private float closest(List<Reaching> hands, Lean lean, float wanted)
    {
        float low = wanted;
        float high = 1F;

        if (this.beyond(hands, lean, wanted) <= 0F)
        {
            return wanted;
        }

        if (this.beyond(hands, lean, 1F) > 0F)
        {
            return high;
        }

        for (int i = 0; i < STEPS; i++)
        {
            float middle = (low + high) * 0.5F;

            if (this.beyond(hands, lean, middle) <= 0F)
            {
                high = middle;
            }
            else
            {
                low = middle;
            }
        }

        return high;
    }

    private void tilt(List<Reaching> hands, Lean lean, float amount)
    {
        RigBone head = this.bone(ProceduralBone.HEAD);
        List<RigBone> upper = present(this.bone(ProceduralBone.TORSO), head, this.bone(ProceduralBone.RIGHT_ARM), this.bone(ProceduralBone.LEFT_ARM));
        RigBone root = common(present(upper.get(0), hands.get(0).arm, this.bone(ProceduralBone.RIGHT_LEG), this.bone(ProceduralBone.LEFT_LEG)));
        RigBone spine = common(upper);
        Quaternionf look = head == null ? null : this.skin(head).getNormalizedRotation(new Quaternionf());
        Quaternionf tilt = this.toModel(this.tilt(lean, amount));

        for (RigBone bone : spine != null && spine != root ? List.of(spine) : tops(upper, root))
        {
            this.move(bone, tilt, lean.hips, new Vector3f());
        }

        if (head != null)
        {
            this.rotate(head, look, 1F);
        }
    }

    private Vector3f leant(Vector3f shoulder, Lean lean, float amount)
    {
        return this.toModel(this.tilt(lean, amount)).transform(new Vector3f(shoulder).sub(lean.hips)).add(lean.hips);
    }

    private Quaternionf tilt(Lean lean, float amount)
    {
        Vector3f axis = new Vector3f(lean.heading.z, 0F, -lean.heading.x);
        float twist = MathUtils.clamp(lean.angle + lean.twist, -TWIST, TWIST);

        if (axis.lengthSquared() < 1.0E-6F)
        {
            return new Quaternionf();
        }

        return new Quaternionf().rotationAxis(lean.limit * amount, axis.normalize()).rotateY(twist * amount);
    }

    private record Lean(Vector3f hips, Vector3f heading, float angle, float twist, float limit)
    {}

    private record Reaching(RigBone arm, Vector3f target, float weight, float length)
    {}
}
