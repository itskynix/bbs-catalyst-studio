package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.entities.RestPose;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.interps.Lerps;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.pose.Transform;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

abstract class BonePoser
{
    protected static final String[] LOWER_NAMES = {"low", "knee", "elbow", "shin", "calf", "forearm", "bend", "fist", "down"};
    protected static final String[] IGNORED_NAMES = {"end", "item", "armor", "pole", "controller"};

    private static final float REACH = 0.995F;
    private static final float ARM = 10F / 16F;
    private static final float FOREARM = 1.2F;
    private static final float FILLED_ELBOW_BEND = MathUtils.toRad(95F);
    private static final float TUCK = 3F / 16F;
    private static final int SWING_STEPS = 6;
    private static final float CROUCH = 0.24F;
    private static final float STIFF_CROUCH = 0.18F;
    private static final float HEEL = 0.08F;
    private static final float FOOT_AHEAD = 0.12F;

    protected final IModel model;
    protected final Map<String, String> assignments;
    protected final boolean flipped;

    protected BonePoser(IModel model, Map<String, String> assignments)
    {
        this.model = model;
        this.assignments = assignments;
        this.flipped = model.isFacingFlipped();
    }

    protected static Quaternionf frame(Vector3f direction, Vector3f axis)
    {
        Vector3f up = new Vector3f(direction).negate();
        Vector3f back = new Vector3f(axis).cross(up);

        return new Quaternionf().setFromNormalized(new Matrix4f().set(
            axis.x, axis.y, axis.z, 0F,
            up.x, up.y, up.z, 0F,
            back.x, back.y, back.z, 0F,
            0F, 0F, 0F, 1F
        ));
    }

    protected RigBone bone(ProceduralBone bone)
    {
        String name = bone.resolve(this.model, this.assignments);
        RigBone found = name.isEmpty() ? null : this.model.getBone(name);

        if (found != null || this.assignments.containsKey(bone.id))
        {
            return found;
        }

        found = this.similar(bone.id);

        return found == null && bone == ProceduralBone.TORSO && this.model instanceof Model ? this.similar("body") : found;
    }

    protected RigBone similar(String id)
    {
        String plain = plain(id);

        for (String key : this.model.getAllGroupKeys())
        {
            if (plain(key).equals(plain))
            {
                return this.model.getBone(key);
            }
        }

        return null;
    }

    protected void fillJoint(RigBone limb, RigBone lower)
    {
        ModelGroup filler = this.filler(limb);

        if (filler == null)
        {
            return;
        }

        float shown = MathUtils.clamp((float) Math.tan(angle(lower.evaluatedRotation()) * 0.5F), 0F, 1F);

        this.write(filler, new Quaternionf());
        filler.current.translate.y = filler.initial.translate.y + filler.cubes.get(0).size.y * (1F - shown);
    }

    protected ModelGroup filler(RigBone limb)
    {
        String name = plain(limb.getBoneName()) + "2";

        for (String child : this.model.getDirectChildrenKeys(limb.getBoneName()))
        {
            if (plain(child).equals(name) && this.model.getBone(child) instanceof ModelGroup group && !group.cubes.isEmpty())
            {
                return group;
            }
        }

        return null;
    }

    protected RigBone lower(RigBone bone)
    {
        for (String child : this.model.getDirectChildrenKeys(bone.getBoneName()))
        {
            String name = child.toLowerCase(Locale.ROOT);

            if (contains(name, LOWER_NAMES) && !contains(name, IGNORED_NAMES))
            {
                return this.model.getBone(child);
            }
        }

        return null;
    }

    protected Vector3f hips(RigBone right, RigBone left)
    {
        if (right == null || left == null)
        {
            Vector3f hip = this.rest(right == null ? left : right);

            return new Vector3f(0F, hip.y, hip.z);
        }

        return this.rest(right).add(this.rest(left)).mul(0.5F);
    }

    protected Quaternionf toModel(Quaternionf rotation)
    {
        return this.flipped ? new Quaternionf(-rotation.x, rotation.y, -rotation.z, rotation.w) : rotation;
    }

    protected Vector3f rest(RigBone bone)
    {
        Vector3f pivot = new Vector3f(bone.getRestTranslation());

        return bone instanceof BOBJBone ? pivot : pivot.mul(1F / 16F);
    }

    protected Quaternionf bind(RigBone bone)
    {
        return bone instanceof BOBJBone bobj ? bobj.boneMat.getNormalizedRotation(new Quaternionf()) : new Quaternionf();
    }

    protected Matrix4f skin(RigBone bone)
    {
        if (bone == null)
        {
            return new Matrix4f();
        }

        Matrix4f matrix = this.skin(bone.getParentBone());
        Transform transform = bone.getBoneTransform();
        Vector3f rest = this.rest(bone);

        if (bone instanceof BOBJBone bobj)
        {
            matrix.mul(bobj.boneMat).translate(transform.translate).rotate(bone.evaluatedRotation()).scale(transform.scale);

            return matrix.mul(bobj.invBoneMat);
        }

        Vector3f pivot = bone.getRestTranslation();

        return matrix
            .translate((pivot.x - transform.translate.x) / 16F, (transform.translate.y - pivot.y) / 16F, (transform.translate.z - pivot.z) / 16F)
            .translate(rest)
            .rotate(bone.evaluatedRotation())
            .scale(transform.scale)
            .translate(-rest.x, -rest.y, -rest.z);
    }

    protected Quaternionf parentRotation(RigBone bone)
    {
        return this.skin(bone.getParentBone()).getNormalizedRotation(new Quaternionf());
    }

    protected Vector3f pivot(RigBone bone)
    {
        return this.skin(bone).transformPosition(this.rest(bone));
    }

    protected void rotate(RigBone bone, Quaternionf rotation, float weight)
    {
        Quaternionf bind = this.bind(bone);
        Quaternionf target = new Quaternionf(bind).conjugate()
            .mul(this.parentRotation(bone).conjugate())
            .mul(rotation)
            .mul(bind)
            .normalize();

        this.write(bone, weight >= 1F ? target : bone.evaluatedRotation().slerp(target, weight));
    }

    protected void move(RigBone bone, Quaternionf rotation, Vector3f pivot, Vector3f offset)
    {
        Matrix4f parent = this.skin(bone.getParentBone());
        Vector3f place = rotation.transform(this.pivot(bone).sub(pivot)).add(pivot).add(offset);
        Quaternionf current = this.skin(bone).getNormalizedRotation(new Quaternionf());

        parent.invert().transformPosition(place);

        if (bone instanceof BOBJBone bobj)
        {
            bobj.transform.translate.set(bobj.invBoneMat.transformPosition(place));
        }
        else
        {
            Vector3f origin = bone.getRestTranslation();

            place.mul(16F).sub(origin);
            bone.getBoneTransform().translate.set(origin.x - place.x, origin.y + place.y, origin.z + place.z);
        }

        this.rotate(bone, new Quaternionf(rotation).mul(current), 1F);
    }

    protected void write(RigBone bone, Quaternionf rotation)
    {
        Transform transform = bone.getBoneTransform();
        Vector3f reference = new Vector3f(transform.rotate);

        bone.setOrient(null);
        transform.rotationMode = Transform.RotationMode.EULER;

        if (bone.isRotationInDegrees())
        {
            Matrices.toCompatibleEulerZYXDegrees(rotation, reference, transform.rotate);
        }
        else
        {
            Matrices.toCompatibleEulerZYXRadians(rotation, reference, transform.rotate);
        }
    }

    protected Vector3f hips()
    {
        RigBone right = this.bone(ProceduralBone.RIGHT_LEG);
        RigBone left = this.bone(ProceduralBone.LEFT_LEG);

        return right == null && left == null ? new Vector3f(0F, 0.75F, 0F) : this.hips(right, left);
    }

    protected List<RigBone> whole()
    {
        return present(this.bone(ProceduralBone.TORSO), this.bone(ProceduralBone.HEAD), this.bone(ProceduralBone.RIGHT_ARM),
            this.bone(ProceduralBone.LEFT_ARM), this.bone(ProceduralBone.RIGHT_LEG), this.bone(ProceduralBone.LEFT_LEG));
    }

    protected void sink(float down, float weight)
    {
        List<RigBone> legs = present(this.bone(ProceduralBone.RIGHT_LEG), this.bone(ProceduralBone.LEFT_LEG));
        List<Vector3f> feet = new ArrayList<>();
        float limit = CROUCH;

        for (RigBone leg : legs)
        {
            RigBone lower = this.lower(leg);

            feet.add(this.skin(lower == null ? leg : lower).transformPosition(this.palm(leg, lower, this.rest(leg), lower == null ? null : this.rest(lower))));
            limit = lower == null ? Math.min(limit, STIFF_CROUCH) : limit;
        }

        float sunk = Math.min(down, limit) * weight;

        if (sunk <= 1.0E-4F || legs.isEmpty())
        {
            return;
        }

        for (RigBone bone : tops(this.whole(), null))
        {
            this.move(bone, new Quaternionf(), new Vector3f(), new Vector3f(0F, -sunk, 0F));
        }

        for (int i = 0; i < legs.size(); i++)
        {
            RigBone leg = legs.get(i);
            RigBone lower = this.lower(leg);
            Vector3f foot = feet.get(i).add(0F, HEEL * sunk / CROUCH, 0F);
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

    protected Matrix4f body(RigBone torso, List<RigBone> upper)
    {
        return this.skin(torso == null ? upper.get(0).getParentBone() : torso);
    }

    protected void tilt(List<RigBone> upper, RigBone root, Quaternionf tilt, Vector3f pivot)
    {
        RigBone spine = common(upper);

        for (RigBone bone : spine != null && spine != root ? List.of(spine) : tops(upper, root))
        {
            this.move(bone, tilt, pivot, new Vector3f());
        }
    }

    protected float sideOf(RigBone arm, Vector3f hips)
    {
        return this.canonical(this.rest(arm).sub(hips)).x < 0F ? -1F : 1F;
    }

    protected Vector3f look(float yaw, float pitch)
    {
        return new Quaternionf().rotateY(MathUtils.toRad(yaw)).rotateX(MathUtils.toRad(this.flipped ? pitch : -pitch)).transform(new Vector3f(0F, 0F, this.flipped ? 1F : -1F));
    }

    protected void nod(RigBone head, Quaternionf body, float nod, float tilt, float turn)
    {
        Quaternionf change = this.toModel(new Quaternionf().rotateY(MathUtils.toRad(turn)).rotateZ(MathUtils.toRad(tilt)).rotateX(-MathUtils.toRad(nod)));
        Quaternionf current = this.skin(head).getNormalizedRotation(new Quaternionf());

        this.rotate(head, new Quaternionf(body).mul(change).mul(new Quaternionf(body).conjugate()).mul(current), 1F);
    }

    protected void poseHead(RigBone head, IEntity entity, Quaternionf body, float transition, float stiffness, float weight)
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

    protected float length(RigBone limb)
    {
        RigBone lower = this.lower(limb);
        Vector3f joint = this.rest(limb);
        Vector3f middle = lower == null ? null : this.rest(lower);
        Vector3f end = this.palm(limb, lower, joint, middle);

        return (lower == null ? joint.distance(end) : joint.distance(middle) + middle.distance(end)) * REACH;
    }

    protected void reach(RigBone arm, EmoteShape.Arm place, Matrix4f body, Vector3f hips, float weight)
    {
        float side = this.sideOf(arm, hips);
        float scale = MathUtils.clamp((this.rest(arm).y - hips.y) * 16F / EmoteShape.SHOULDER_HEIGHT, 0.5F, 2F) / 16F;
        Vector3f target = body.transformPosition(this.canonical(place.place(side)).mul(scale).add(hips));

        this.reach(arm, target, body.transformDirection(this.canonical(place.pole(side))), weight * place.weight());
    }

    protected void reach(RigBone arm, Vector3f target, Vector3f pole, float weight)
    {
        this.solve(arm, target, pole, weight, false);
    }

    protected void step(RigBone leg, Vector3f target, Vector3f pole, float weight)
    {
        this.solve(leg, target, pole, weight, true);
    }

    private void solve(RigBone arm, Vector3f target, Vector3f pole, float weight, boolean knee)
    {
        RigBone lower = this.lower(arm);
        Vector3f shoulder = this.rest(arm);
        Vector3f elbow = lower == null ? null : this.rest(lower);
        Vector3f palm = this.palm(arm, lower, shoulder, elbow);
        Vector3f from = this.pivot(arm);
        float length = (lower == null ? shoulder.distance(palm) : shoulder.distance(elbow) + elbow.distance(palm)) * REACH;
        float distance = from.distance(target);

        if (weight <= 0F || distance < 1.0E-3F)
        {
            return;
        }

        Vector3f direction = this.canonical(new Vector3f(target).sub(from)).normalize();
        Vector3f outward = this.canonical(new Vector3f(pole));

        outward.sub(new Vector3f(direction).mul(outward.dot(direction))).normalize();

        Vector3f axis = knee ? new Vector3f(direction).cross(outward).normalize() : new Vector3f(outward).cross(direction).normalize();
        Vector3f via = this.parentRotation(arm).transform(this.canonical(new Vector3f(this.sideOf(arm, this.hips()) * 0.8F, 0F, -0.6F)));

        if (lower == null)
        {
            this.swing(arm, this.skin(arm).getNormalizedRotation(new Quaternionf()), this.turn(shoulder, palm, direction, axis), new Vector3f(palm).sub(shoulder), via, weight);

            if (distance < length)
            {
                Vector3f back = new Vector3f(from).sub(target).normalize(Math.min(length - distance, TUCK) * weight);

                this.move(arm, new Quaternionf(), new Vector3f(), back);
            }

            return;
        }

        float a = shoulder.distance(elbow);
        float b = elbow.distance(palm);
        float nearest = this.nearest(arm, a, b);
        float reach = MathUtils.clamp(distance, nearest, a + b);
        float bend = (float) Math.acos(MathUtils.clamp((a * a + reach * reach - b * b) / (2F * a * reach), -1F, 1F));
        Vector3f upper = new Vector3f(direction).mul((float) Math.cos(bend)).add(new Vector3f(outward).mul((float) Math.sin(bend)));
        Vector3f fore = new Vector3f(direction).mul(reach).sub(new Vector3f(upper).mul(a)).normalize();

        Quaternionf upperNow = this.skin(arm).getNormalizedRotation(new Quaternionf());
        Quaternionf foreNow = this.skin(lower).getNormalizedRotation(new Quaternionf());

        this.swing(arm, upperNow, this.turn(shoulder, elbow, upper, axis), new Vector3f(elbow).sub(shoulder), via, weight);
        this.swing(lower, foreNow, this.turn(elbow, palm, fore, axis), new Vector3f(palm).sub(elbow), via, weight);
        this.fillJoint(arm, lower);
    }

    private float nearest(RigBone limb, float a, float b)
    {
        return (float) Math.sqrt(a * a + b * b + 2F * a * b * Math.cos(this.filler(limb) == null ? Math.PI * 0.8D : FILLED_ELBOW_BEND));
    }

    protected float folded(RigBone limb, RigBone lower)
    {
        Vector3f joint = this.rest(limb);
        Vector3f middle = this.rest(lower);

        return this.nearest(limb, joint.distance(middle), middle.distance(this.palm(limb, lower, joint, middle)));
    }

    protected Vector3f palm(RigBone arm, RigBone lower, Vector3f shoulder, Vector3f elbow)
    {
        Vector3f palm = (lower == null ? arm : lower) instanceof ModelGroup group ? HandPoser.palm(group) : null;

        if (palm != null && palm.y < (elbow == null ? shoulder : elbow).y - HandPoser.PALM)
        {
            return palm;
        }

        return elbow == null ? new Vector3f(shoulder).sub(0F, ARM, 0F) : new Vector3f(elbow).sub(shoulder).mul(FOREARM).add(elbow);
    }

    protected Quaternionf turn(Vector3f from, Vector3f to, Vector3f direction, Vector3f axis)
    {
        Vector3f rest = this.canonical(new Vector3f(to).sub(from)).normalize();
        Vector3f hinge = new Vector3f(1F, 0F, 0F).sub(new Vector3f(rest).mul(rest.x)).normalize();

        return this.toModel(frame(direction, axis).mul(frame(rest, hinge).conjugate()));
    }

    protected Vector3f canonical(Vector3f vector)
    {
        return this.flipped ? vector.mul(-1F, 1F, -1F) : vector;
    }

    private static Vector3f across(Vector3f vector, Vector3f line)
    {
        float length = line.lengthSquared();

        return length < 1.0E-6F ? new Vector3f(vector) : new Vector3f(vector).sub(new Vector3f(line).mul(vector.dot(line) / length));
    }

    private void swing(RigBone bone, Quaternionf now, Quaternionf target, Vector3f rest, Vector3f via, float weight)
    {
        if (weight >= 1F)
        {
            this.rotate(bone, target, 1F);

            return;
        }

        Vector3f from = now.transform(new Vector3f(rest)).normalize();
        Vector3f to = target.transform(new Vector3f(rest)).normalize();
        float around = MathUtils.clamp(-from.dot(to), 0F, 1F);
        Vector3f line = new Vector3f(to).sub(from);
        Vector3f arc = across(via, line);
        Quaternionf turned = new Quaternionf(now);

        arc.add(across(new Vector3f(0F, -1F, 0F), line).mul(1F - Math.min(arc.length(), 1F)));
        Quaternionf reached = null;
        Vector3f last = from;

        for (int i = 1; i <= SWING_STEPS * 2; i++)
        {
            float x = i <= SWING_STEPS ? weight * i / SWING_STEPS : weight + (1F - weight) * (i - SWING_STEPS) / SWING_STEPS;
            Vector3f next = new Vector3f(from).lerp(to, x).add(new Vector3f(arc).mul(4F * x * (1F - x) * around)).normalize();

            turned.premul(new Quaternionf().rotationTo(last, next)).normalize();
            last = next;

            if (i == SWING_STEPS)
            {
                reached = new Quaternionf(turned);
            }
        }

        Quaternionf twist = new Quaternionf(target).mul(turned.conjugate());
        float angle = 2F * (float) Math.atan2(to.dot(twist.x, twist.y, twist.z), twist.w);
        Vector3f place = reached.transform(new Vector3f(rest)).normalize();

        angle -= MathUtils.PI * 2F * Math.round(angle / (MathUtils.PI * 2F));

        this.rotate(bone, new Quaternionf().rotationAxis(angle * weight, place).mul(reached), 1F);
    }

    protected static float angle(Quaternionf rotation)
    {
        return 2F * (float) Math.acos(MathUtils.clamp(Math.abs(rotation.w), 0F, 1F));
    }

    protected static String plain(String name)
    {
        return name.replace("_", "").replace(" ", "").toLowerCase(Locale.ROOT);
    }

    protected static boolean contains(String name, String[] parts)
    {
        for (String part : parts)
        {
            if (name.contains(part))
            {
                return true;
            }
        }

        return false;
    }

    protected static List<RigBone> present(RigBone... bones)
    {
        List<RigBone> list = new ArrayList<>();

        for (RigBone bone : bones)
        {
            if (bone != null)
            {
                list.add(bone);
            }
        }

        return list;
    }

    protected static List<RigBone> chain(RigBone bone)
    {
        List<RigBone> chain = new ArrayList<>();

        while (bone != null)
        {
            chain.add(bone);

            bone = bone.getParentBone();
        }

        return chain;
    }

    protected static RigBone common(List<RigBone> bones)
    {
        if (bones.isEmpty())
        {
            return null;
        }

        List<RigBone> shared = chain(bones.get(0));

        for (RigBone bone : bones)
        {
            shared.retainAll(chain(bone));
        }

        return shared.isEmpty() ? null : shared.get(0);
    }

    protected static Set<RigBone> tops(List<RigBone> bones, RigBone root)
    {
        Set<RigBone> tops = new LinkedHashSet<>();

        for (RigBone bone : bones)
        {
            RigBone top = null;

            for (RigBone step : chain(bone))
            {
                if (step == root)
                {
                    break;
                }

                top = step;
            }

            if (top != null)
            {
                tops.add(top);
            }
        }

        return tops;
    }
}
