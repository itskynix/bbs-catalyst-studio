package mchorse.bbs_mod.cubic.animation;

import mchorse.bbs_mod.bobj.BOBJBone;
import mchorse.bbs_mod.cubic.IModel;
import mchorse.bbs_mod.cubic.RigBone;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.utils.MathUtils;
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
