package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.forms.entities.Emote;
import mchorse.bbs_mod.forms.entities.EmoteLayer;
import mchorse.bbs_mod.forms.entities.EmoteState;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.RestChannel;
import mchorse.bbs_mod.forms.entities.RestPose;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

public class RestPoser extends BonePoser
{
    private static final Limb HANGING = new Limb(pitch(84F, 6F), pitch(4F, 0F));
    private static final Limb STRETCHED = new Limb(pitch(90F, 5F), pitch(87F, 5F));
    private static final Limb CROSSED = crossed();
    private static final Limb STRAIGHT = new Limb(new Quaternionf(), new Quaternionf());
    private static final Limb CURLED = new Limb(pitch(48F, 0F), pitch(-22F, 0F));

    private static final Limb RAISED = leaning(136F, 3F, 2F, 3F);
    private static final Limb APART = leaning(84F, 14F, 4F, 4F);
    private static final Limb TUCKED = leaning(108F, 2F, -24F, 0F);
    private static final Limb SPREAD = new Limb(roll(26F), roll(26F));

    private static final Limb ARMS_ON_KNEES = new Limb(pitch(16F, 0F), pitch(52F, -16F));
    private static final Limb ARMS_TO_FACE = new Limb(pitch(14F, 0F), pitch(142F, -30F));
    private static final Limb ARMS_RELAXED = new Limb(pitch(2F, 3F), pitch(34F, -8F));
    private static final Limb ARMS_BESIDE = new Limb(roll(5F), roll(4F));
    private static final Limb ARMS_FOLDED = new Limb(pitch(58F, 0F), pitch(100F, -12F));

    private static final float RIGID_CROSSED_TURN = 32F;
    private static final float RIGID_ARM_PITCH = 34F;
    private static final float FILLED_ELBOW_BEND = MathUtils.toRad(95F);
    private static final float PILLOW = 2F / 16F;
    private static final float ARM_TUCK = 4F / 16F;
    private static final float ARM_FORWARD = 1F / 16F;

    public static void apply(IModel model, Map<String, String> assignments, IEntity entity, float transition)
    {
        RestPose rest = entity == null ? null : entity.getRest();

        if (rest != null && rest.isActive())
        {
            new RestPoser(model, assignments).pose(entity, rest, transition);
        }
    }

    private static Quaternionf pitch(float pitch, float outward)
    {
        return new Quaternionf().rotateY(-MathUtils.toRad(outward)).rotateX(MathUtils.toRad(pitch));
    }

    private static Quaternionf roll(float outward)
    {
        return new Quaternionf().rotateZ(MathUtils.toRad(outward));
    }

    private static Limb leaning(float thigh, float thighOut, float shin, float shinOut)
    {
        return new Limb(pitch(thigh, thighOut), pitch(shin, shinOut));
    }

    private static Limb crossed()
    {
        Vector3f thigh = new Vector3f(0.74F, 0.02F, -0.67F).normalize();
        Vector3f shin = new Vector3f(-0.94F, -0.05F, -0.34F).normalize();
        Vector3f axis = new Vector3f(shin).cross(thigh).normalize();

        return new Limb(frame(thigh, axis), frame(shin, axis));
    }

    private static Quaternionf mirror(Quaternionf rotation)
    {
        return new Quaternionf(rotation.x, -rotation.y, -rotation.z, rotation.w);
    }

    private RestPoser(IModel model, Map<String, String> assignments)
    {
        super(model, assignments);
    }

    private void pose(IEntity entity, RestPose rest, float transition)
    {
        RigBone head = this.bone(ProceduralBone.HEAD);
        RigBone torso = this.bone(ProceduralBone.TORSO);
        RigBone rightArm = this.bone(ProceduralBone.RIGHT_ARM);
        RigBone leftArm = this.bone(ProceduralBone.LEFT_ARM);
        RigBone rightLeg = this.bone(ProceduralBone.RIGHT_LEG);
        RigBone leftLeg = this.bone(ProceduralBone.LEFT_LEG);

        if (rightLeg == null && leftLeg == null)
        {
            return;
        }

        float sitting = rest.get(RestChannel.SITTING, transition);
        float lying = rest.get(RestChannel.LYING, transition);
        float side = rest.get(RestChannel.SIDE, transition);
        float weight = RestPose.weight(sitting, lying);

        if (weight <= 0F)
        {
            return;
        }

        float lean = rest.get(RestChannel.LEAN, transition) * sitting * (1F - lying);
        float toLying = lying / (sitting * (1F - lying) + lying);
        float legs = rest.get(RestChannel.LEGS, transition);
        List<RigBone> upper = present(torso, head, rightArm, leftArm);
        List<RigBone> all = present(torso, head, rightArm, leftArm, rightLeg, leftLeg);
        RigBone root = common(all);
        RigBone spine = common(upper);

        this.poseLeg(rightLeg, false, legs, toLying, side, weight);
        this.poseLeg(leftLeg, true, legs, toLying, side, weight);

        Vector3f hips = this.hips(rightLeg, leftLeg);

        if (lean != 0F)
        {
            Quaternionf tilt = this.toModel(new Quaternionf().rotateX(MathUtils.toRad(RestPose.leanAngle(lean))));

            if (spine != null && spine != root)
            {
                this.move(spine, tilt, this.pivot(spine), new Vector3f());
            }
            else
            {
                for (RigBone bone : tops(upper, root))
                {
                    this.move(bone, tilt, hips, new Vector3f());
                }
            }
        }

        boolean using = ItemUsePose.get(entity, true) != null || ItemUsePose.get(entity, false) != null;
        float swing = entity.getHandSwingProgress(transition);
        float free = using ? 0F : 1F - (float) Math.sqrt(Math.max(Math.sin(swing * Math.PI), 0D));
        float leanChannel = rest.get(RestChannel.LEAN, transition);

        this.poseArm(rightArm, false, leanChannel, toLying, side, weight * free);
        this.poseArm(leftArm, true, leanChannel, toLying, side, using ? 0F : weight);

        EmoteState emotes = entity.getEmotes();
        List<EmoteLayer> styles = emotes == null ? List.of() : emotes.getStyles(transition);

        for (EmoteLayer style : styles)
        {
            float share = weight * (style.emote().kind == Emote.Kind.LYING ? toLying : 1F - toLying);
            float amount = share * style.weight();

            this.poseStyle(style, share * style.part(styles, Emote::usesLegs), using ? 0F : amount * free, using ? 0F : amount);
        }

        Quaternionf body = this.toModel(RestPose.bodyRotation(lying, side));

        this.poseHead(head, entity, body, transition, RestPose.stiffness(lying, side), MathUtils.clamp(Math.abs(lean) + lying, 0F, 1F));

        for (EmoteLayer style : styles)
        {
            float nod = EmoteShape.of(style.emote(), style.time()).nod;

            if (head != null && nod != 0F)
            {
                this.nod(head, new Quaternionf(), nod * weight * style.fading() * (style.emote().kind == Emote.Kind.LYING ? toLying : 1F - toLying), 0F, 0F);
            }
        }

        this.settle(head, side > 0F ? rightArm : leftArm, lying, side);

        Vector3f drop = new Vector3f(0F, RestPose.hipHeight(hips.y, weight, lying, side) - hips.y, 0F);

        for (RigBone bone : root == null ? tops(all, null) : List.of(root))
        {
            this.move(bone, body, hips, drop);
        }
    }

    private void poseLeg(RigBone leg, boolean left, float legs, float lying, float side, float weight)
    {
        if (leg == null)
        {
            return;
        }

        RigBone lower = this.lower(leg);
        Limb seated = HANGING.blend(legs >= 0F ? STRETCHED : CROSSED, Math.abs(legs));
        Limb down = STRAIGHT.blend(CURLED, RestPose.across(side));
        Limb target = seated.blend(down, lying);

        if (lower == null)
        {
            Quaternionf crossed = pitch(86F, RIGID_CROSSED_TURN);
            Quaternionf upper = new Quaternionf(legs >= 0F ? seated.upper : new Quaternionf(HANGING.upper).slerp(crossed, -legs)).slerp(down.upper, lying);

            this.rotate(leg, this.side(upper, left), weight);

            return;
        }

        this.rotate(leg, this.side(target.upper, left), weight);
        this.rotate(lower, this.side(target.lower, left), weight);
        this.fillJoint(leg, lower);
    }

    private void poseStyle(EmoteLayer style, float weight, float rightArm, float leftArm)
    {
        switch (style.emote())
        {
            case LEG_OVER -> this.poseLegs(leaning(112F, -24F, 24F, -18F), HANGING, weight, false);
            case KNEES_HUGGED -> this.poseLegs(RAISED, RAISED, weight, false);
            case ELBOWS_ON_KNEES -> this.poseLegs(APART, APART, weight, false);
            case ONE_KNEE -> this.poseLegs(RAISED, CROSSED, weight, false);
            case FETAL -> this.poseLegs(TUCKED, TUCKED, weight, false);
            case STARFISH -> this.poseLegs(SPREAD, SPREAD, weight, true);
        }

        EmoteShape shape = EmoteShape.of(style.emote(), style.time());
        Vector3f hips = this.hips();
        boolean attached = style.emote().kind == Emote.Kind.LYING || style.emote() == Emote.ARMS_SPREAD;
        RigBone right = this.bone(ProceduralBone.RIGHT_ARM);
        RigBone left = this.bone(ProceduralBone.LEFT_ARM);

        for (RigBone arm : present(right, left))
        {
            Matrix4f body = attached ? this.body(this.bone(ProceduralBone.TORSO), List.of(arm)) : new Matrix4f();

            this.reach(arm, arm == right ? shape.right : shape.left, body, hips, arm == right ? rightArm : leftArm);
        }
    }

    private void poseLegs(Limb right, Limb left, float weight, boolean rigid)
    {
        this.bendLeg(this.bone(ProceduralBone.RIGHT_LEG), right, false, weight, rigid);
        this.bendLeg(this.bone(ProceduralBone.LEFT_LEG), left, true, weight, rigid);
    }

    private void bendLeg(RigBone leg, Limb limb, boolean left, float weight, boolean rigid)
    {
        RigBone lower = leg == null ? null : this.lower(leg);

        if (leg == null || weight <= 0F || lower == null && !rigid)
        {
            return;
        }

        this.rotate(leg, this.side(limb.upper, left), weight);

        if (lower != null)
        {
            this.rotate(lower, this.side(limb.lower, left), weight);
            this.fillJoint(leg, lower);
        }
    }

    private void poseArm(RigBone arm, boolean left, float lean, float lying, float side, float weight)
    {
        if (arm == null || weight <= 0F)
        {
            return;
        }

        RigBone lower = this.lower(arm);
        Limb seated = ARMS_ON_KNEES.blend(lean >= 0F ? ARMS_TO_FACE : ARMS_RELAXED, Math.abs(lean));
        Limb down = ARMS_BESIDE.blend(ARMS_FOLDED, RestPose.across(side));

        if (lower == null)
        {
            Quaternionf upper = pitch(RIGID_ARM_PITCH + (lean > 0F ? 50F * lean : 16F * lean), -4F).slerp(down.upper, lying);

            this.rotate(arm, this.side(upper, left), weight);

            return;
        }

        Limb target = seated.blend(down, lying);

        if (this.filler(arm) != null)
        {
            target = target.limit(FILLED_ELBOW_BEND);
        }

        this.rotate(arm, this.side(target.upper, left), weight);
        this.rotate(lower, this.side(target.lower, left), weight);
        this.fillJoint(arm, lower);
    }

    private void poseHead(RigBone head, IEntity entity, Quaternionf body, float transition, float stiffness, float weight)
    {
        if (head == null || weight <= 0F)
        {
            return;
        }

        float bodyYaw = Lerps.lerp(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition);
        float headYaw = Lerps.lerp(entity.getPrevHeadYaw(), entity.getHeadYaw(), transition);
        float pitch = Lerps.lerp(entity.getPrevPitch(), entity.getPitch(), transition);
        Vector3f front = this.toModel(new Quaternionf()).transform(new Vector3f(0F, 0F, this.flipped ? 1F : -1F));
        Vector3f look = new Quaternionf().rotateY(MathUtils.toRad(bodyYaw - headYaw)).rotateX(MathUtils.toRad(this.flipped ? pitch : -pitch)).transform(new Vector3f(front));
        Quaternionf neck = this.parentRotation(head);

        new Quaternionf(body).mul(neck).invert().transform(look);

        this.rotate(head, neck.mul(RestPose.headTurn(front, look, stiffness)), weight);
    }

    private void settle(RigBone head, RigBone under, float lying, float side)
    {
        float front = this.flipped ? 1F : -1F;
        float pillow = PILLOW * lying * (1F - Math.abs(side));
        float tuck = lying * RestPose.across(side);

        if (head != null && pillow != 0F)
        {
            this.move(head, new Quaternionf(), new Vector3f(), new Vector3f(0F, 0F, front * pillow));
        }

        if (under != null && tuck > 0F)
        {
            this.move(under, new Quaternionf(), new Vector3f(), new Vector3f(front * Math.signum(side) * ARM_TUCK * tuck, 0F, front * ARM_FORWARD * tuck));
        }
    }

    private Quaternionf side(Quaternionf rotation, boolean left)
    {
        return this.toModel(left ? mirror(rotation) : new Quaternionf(rotation));
    }

    private record Limb(Quaternionf upper, Quaternionf lower)
    {
        public Limb limit(float max)
        {
            float bend = angle(new Quaternionf(this.upper).conjugate().mul(this.lower));

            return bend <= max ? this : new Limb(new Quaternionf(this.upper).slerp(this.lower, 1F - max / bend), this.lower);
        }

        public Limb blend(Limb limb, float amount)
        {
            return new Limb(new Quaternionf(this.upper).slerp(limb.upper, amount), new Quaternionf(this.lower).slerp(limb.lower, amount));
        }
    }
}
