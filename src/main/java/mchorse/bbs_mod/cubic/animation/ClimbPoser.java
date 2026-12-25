package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.climb.Climb;
import mchorse.bbs_mod.climb.ClimbChannel;
import mchorse.bbs_mod.climb.ClimbFrame;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.forms.entities.HandHold;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;
import java.util.Map;

public class ClimbPoser extends BonePoser
{
    private static final float LIFT = 0.4F;

    private final Matrix4f toModel;
    private final Vector3d position;

    public static void apply(IModel model, Map<String, String> assignments, IEntity entity, Matrix4f toModel, Vector3d position, float transition)
    {
        Climb climb = entity.getClimb();
        ClimbFrame frame = climb == null ? null : climb.getFrame(transition);
        float weight = frame == null ? 0F : climb.getWeight(transition) * frame.get(ClimbChannel.WEIGHT);

        if (weight > 0F)
        {
            new ClimbPoser(model, assignments, toModel, position).pose(entity, frame, climb.getTime(transition), weight, transition);
        }
    }

    private ClimbPoser(IModel model, Map<String, String> assignments, Matrix4f toModel, Vector3d position)
    {
        super(model, assignments);

        this.toModel = toModel;
        this.position = position;
    }

    private void pose(IEntity entity, ClimbFrame frame, float time, float weight, float transition)
    {
        List<RigBone> all = this.whole();
        RigBone root = common(all);
        RigBone head = this.bone(ProceduralBone.HEAD);
        Vector3f hips = this.hips();
        Vector3f sink = this.toModel.transformDirection(new Vector3f(0F, frame.get(ClimbChannel.SINK) * weight, 0F));
        Quaternionf tilt = this.toModel(new Quaternionf().rotateX(-MathUtils.toRad(frame.pitch(time) * weight)).rotateZ(-MathUtils.toRad(frame.roll(time) * weight)));

        for (RigBone bone : root == null ? tops(all, null) : List.of(root))
        {
            this.move(bone, tilt, hips, sink);
        }

        float lift = this.lift(frame, weight);

        for (RigBone bone : lift <= 0F ? List.<RigBone>of() : root == null ? tops(all, null) : List.of(root))
        {
            this.move(bone, new Quaternionf(), new Vector3f(), new Vector3f(0F, lift, 0F));
        }

        this.poseHead(head, entity, new Quaternionf(), transition, 0F, weight);

        if (head != null)
        {
            this.nod(head, new Quaternionf(), frame.get(ClimbChannel.NOD) * weight, 0F, -frame.get(ClimbChannel.GLANCE) * weight);
        }

        this.poseArm(frame, true, hips, entity.getClimb().isCarried(), weight);
        this.poseArm(frame, false, hips, entity.getClimb().isCarried(), weight);
        this.poseLeg(frame, true, time, lift * frame.get(ClimbChannel.LOOSE), weight);
        this.poseLeg(frame, false, time, lift * frame.get(ClimbChannel.LOOSE), weight);
    }

    private float lift(ClimbFrame frame, float weight)
    {
        float lift = 0F;

        for (boolean right : new boolean[] {true, false})
        {
            RigBone arm = this.bone(right ? ProceduralBone.RIGHT_ARM : ProceduralBone.LEFT_ARM);

            if (arm == null)
            {
                continue;
            }

            Vector3f away = this.place(frame.hand(right)).sub(this.pivot(arm));
            float length = this.length(arm);
            float across = away.x * away.x + away.z * away.z;
            float reach = (float) Math.sqrt(Math.max(length * length - across, 0F));
            float share = weight * HandHold.ease(frame.get(ClimbChannel.RIGHT_HAND.of(right)) * 2F - 1F);

            lift = Math.max(lift, MathUtils.clamp(away.y - reach, 0F, LIFT) * share);
        }

        return lift;
    }

    private void poseArm(ClimbFrame frame, boolean right, Vector3f hips, boolean carried, float weight)
    {
        RigBone arm = this.bone(right ? ProceduralBone.RIGHT_ARM : ProceduralBone.LEFT_ARM);

        if (arm == null)
        {
            return;
        }

        Vector3f target = this.place(frame.hand(right));
        float beyond = this.pivot(arm).distance(target) - this.length(arm);
        float side = this.sideOf(arm, hips);

        this.reach(arm, target, this.canonical(new Vector3f(side * 0.75F, -0.35F, 0.6F)), weight * frame.get(ClimbChannel.RIGHT_HAND.of(right)) * (carried ? 1F : HandHold.reach(beyond)));
    }

    private void poseLeg(ClimbFrame frame, boolean right, float time, float lift, float weight)
    {
        RigBone leg = this.bone(right ? ProceduralBone.RIGHT_LEG : ProceduralBone.LEFT_LEG);

        if (leg == null)
        {
            return;
        }

        float side = right ? 1F : -1F;
        float splay = frame.get(ClimbChannel.RIGHT_KNEE.of(right));
        Vector3f pole = new Vector3f(side * splay, 0.35F * splay, splay - 1F - 0.25F * splay);

        this.step(leg, this.place(frame.foot(right, time)).add(0F, lift, 0F), this.canonical(pole), weight);
    }

    private Vector3f place(Vector3d world)
    {
        return this.toModel.transformPosition(world.sub(this.position).get(new Vector3f()));
    }
}
