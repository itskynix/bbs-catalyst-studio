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
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

public class EmotePoser extends BonePoser
{
    private static final float WALL_TILT = 9F;
    private static final float WALL_KNEE = 40F;
    private static final float WALL_FOOT = -46F;
    private static final float AIM_LENGTH = 0.62F;
    private static final float AIM_SIDE = 100F;

    public static void apply(IModel model, Map<String, String> assignments, IEntity entity, float transition)
    {
        EmoteState state = entity == null ? null : entity.getEmotes();
        List<EmoteLayer> layers = state == null ? List.of() : state.getGestures(transition);

        if (layers.isEmpty())
        {
            return;
        }

        EmotePoser poser = new EmotePoser(model, assignments);
        RestPose rest = entity.getRest();
        float standing = rest == null ? 1F : 1F - RestPose.weight(rest.get(RestChannel.SITTING, transition), rest.get(RestChannel.LYING, transition));
        boolean using = ItemUsePose.get(entity, true) != null || ItemUsePose.get(entity, false) != null;
        float swing = (float) Math.sqrt(Math.max(Math.sin(entity.getHandSwingProgress(transition) * Math.PI), 0D));

        for (EmoteLayer layer : layers)
        {
            poser.pose(entity, EmoteShape.of(layer.emote(), layer.time()), layer.fading(), standing,
                using ? 0F : layer.part(layers, Emote::usesRightArm) * (1F - swing), using ? 0F : layer.part(layers, Emote::usesLeftArm), transition);
        }
    }

    private EmotePoser(IModel model, Map<String, String> assignments)
    {
        super(model, assignments);
    }

    private void pose(IEntity entity, EmoteShape shape, float weight, float standing, float rightWeight, float leftWeight, float transition)
    {
        RigBone head = this.bone(ProceduralBone.HEAD);
        RigBone torso = this.bone(ProceduralBone.TORSO);
        RigBone right = this.bone(ProceduralBone.RIGHT_ARM);
        RigBone left = this.bone(ProceduralBone.LEFT_ARM);
        List<RigBone> upper = present(torso, head, right, left);

        if (upper.isEmpty())
        {
            return;
        }

        if (shape.wall > 0F && standing > 0F)
        {
            this.leanOnWall(upper, shape.wall * weight * standing);
        }

        Vector3f hips = this.hips();

        if (shape.sink > 0F && standing > 0F)
        {
            this.sink(shape.sink / 16F, weight * standing);
        }

        if (shape.bend != 0F || shape.sway != 0F || shape.twist != 0F)
        {
            this.bend(torso, upper, hips, shape, weight);
        }

        Matrix4f body = this.body(torso, upper);

        this.poseArm(right, shape.right, body, hips, rightWeight, shape.shoulders * weight, shape.aimed ? this.look(entity, transition) : null);
        this.poseArm(left, shape.left, body, hips, leftWeight, shape.shoulders * weight, null);
        this.nod(head, body, shape, weight);
    }

    private void leanOnWall(List<RigBone> upper, float weight)
    {
        RigBone right = this.bone(ProceduralBone.RIGHT_LEG);
        RigBone left = this.bone(ProceduralBone.LEFT_LEG);
        RigBone lower = right == null ? null : this.lower(right);
        List<RigBone> all = present(right, left);

        all.addAll(upper);

        if (lower != null)
        {
            this.rotate(right, this.toModel(new Quaternionf().rotateX(MathUtils.toRad(WALL_KNEE))), weight);
            this.rotate(lower, this.toModel(new Quaternionf().rotateX(MathUtils.toRad(WALL_FOOT))), weight);
            this.fillJoint(right, lower);
        }

        RigBone root = common(all);
        Quaternionf tilt = this.toModel(new Quaternionf().rotateX(MathUtils.toRad(WALL_TILT * weight)));

        for (RigBone bone : root == null ? tops(all, null) : List.of(root))
        {
            this.move(bone, tilt, new Vector3f(), new Vector3f());
        }

        RigBone head = this.bone(ProceduralBone.HEAD);

        if (head != null)
        {
            this.rotate(head, tilt.conjugate().mul(this.skin(head).getNormalizedRotation(new Quaternionf())), 1F);
        }
    }

    private void bend(RigBone torso, List<RigBone> upper, Vector3f hips, EmoteShape shape, float weight)
    {
        Matrix4f body = this.body(torso, upper);
        Quaternionf frame = body.getNormalizedRotation(new Quaternionf());
        Quaternionf tilt = new Quaternionf(frame).mul(this.toModel(new Quaternionf().rotateY(MathUtils.toRad(shape.twist * weight)).rotateZ(MathUtils.toRad(shape.sway * weight)).rotateX(MathUtils.toRad(shape.bend * weight)))).mul(frame.conjugate());
        Vector3f pivot = body.transformPosition(new Vector3f(hips));

        this.tilt(upper, common(this.whole()), tilt, pivot);
    }

    private void poseArm(RigBone arm, EmoteShape.Arm place, Matrix4f body, Vector3f hips, float weight, float raise, Vector3f look)
    {
        if (arm == null || place == null || weight * place.weight() <= 0F)
        {
            return;
        }

        if (raise > 0F)
        {
            this.move(arm, new Quaternionf(), new Vector3f(), body.transformDirection(new Vector3f(0F, raise / 16F, 0F)));
        }

        if (look == null)
        {
            this.reach(arm, place, body, hips, weight);

            return;
        }

        float side = Math.abs(MathUtils.toDeg((float) Math.atan2(look.x, this.flipped ? look.z : -look.z)));
        Vector3f pole = body.transformDirection(this.canonical(place.pole(this.sideOf(arm, hips))));

        this.reach(arm, this.pivot(arm).add(new Vector3f(look).mul(AIM_LENGTH)), pole, weight * (side < AIM_SIDE ? 1F : MathUtils.clamp((130F - side) / 30F, 0F, 1F)));
    }

    private Vector3f look(IEntity entity, float transition)
    {
        float bodyYaw = lerpAngle(entity.getPrevBodyYaw(), entity.getBodyYaw(), transition);
        float headYaw = lerpAngle(entity.getPrevHeadYaw(), entity.getHeadYaw(), transition);
        float pitch = lerpAngle(entity.getPrevPitch(), entity.getPitch(), transition);

        return this.look(bodyYaw - headYaw, pitch);
    }

    private static float lerpAngle(float from, float to, float x)
    {
        return from + (to - from) * x;
    }

    private void nod(RigBone head, Matrix4f body, EmoteShape shape, float weight)
    {
        if (head == null || shape.nod == 0F && shape.tilt == 0F && shape.turn == 0F)
        {
            return;
        }

        this.nod(head, body.getNormalizedRotation(new Quaternionf()), shape.nod * weight, shape.tilt * weight, shape.turn * weight);
    }
}
