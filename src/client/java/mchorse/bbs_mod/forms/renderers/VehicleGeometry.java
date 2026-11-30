package mchorse.bbs_mod.forms.renderers;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.ValueVehicleParts;
import mchorse.bbs_mod.forms.renderers.utils.FormFrameCache;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.utils.MathUtils;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class VehicleGeometry
{
    private static final Map<ModelForm, Object[]> GUESSED = new WeakHashMap<>();
    private static final Map<ModelForm, Object[]> WHEELS = new WeakHashMap<>();

    public static final class Wheels
    {
        public final Vector3f[] points = new Vector3f[4];
        public float front = 1F;
        public float left = 1F;
        public final Vector3f middle = new Vector3f();
        public final Vector3f footMin = new Vector3f(-1F, 0F, -2F);
        public final Vector3f footMax = new Vector3f(1F, 1.6F, 2F);
        public boolean fromBones;

        public float wheelbase()
        {
            return Math.max(Math.abs((this.points[0].z + this.points[1].z) - (this.points[2].z + this.points[3].z)) / 2F, 0.5F);
        }

        public float track()
        {
            return Math.max(Math.abs((this.points[0].x + this.points[2].x) - (this.points[1].x + this.points[3].x)) / 2F, 0.5F);
        }
    }

    public static Vector3f toActor(Vector3f pixel)
    {
        return new Vector3f(-pixel.x / 16F, pixel.y / 16F, -pixel.z / 16F);
    }

    public static Wheels wheels(ModelForm form)
    {
        Model model = getModel(form);
        String[] bones = {form.boneWheelFL.get(), form.boneWheelFR.get(), form.boneWheelRL.get(), form.boneWheelRR.get()};
        String key = String.join("\n", bones) + "\n" + form.wheelRadius.get();
        Object[] cached = WHEELS.get(form);

        if (cached != null && cached[0] == model && key.equals(cached[1]))
        {
            return (Wheels) cached[2];
        }

        Wheels wheels = new Wheels();
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();

        if (modelBounds(model, min, max))
        {
            wheels.footMin.set(-max.x / 16F, min.y / 16F, -max.z / 16F);
            wheels.footMax.set(-min.x / 16F, max.y / 16F, -min.z / 16F);
        }

        Vector3f middle = new Vector3f(wheels.footMin).add(wheels.footMax).mul(0.5F);
        boolean[] found = new boolean[4];

        for (int i = 0; i < 4; i++)
        {
            ModelGroup group = bones[i].isEmpty() || model == null ? null : model.getGroup(bones[i]);

            if (group == null)
            {
                continue;
            }

            Vector3f pivot = toActor(group.initial.translate);
            float contact = !form.wheelRadius.isDefault() || !bounds(model, bones[i], min, max) ? pivot.y - form.wheelRadius.get() : min.y / 16F;

            wheels.points[i] = new Vector3f(pivot.x, contact, pivot.z);
            found[i] = true;
            wheels.fromBones = true;
        }

        for (int i = 0; i < 4; i++)
        {
            if (found[i])
            {
                boolean ahead = wheels.points[i].z >= middle.z;
                boolean onPlus = wheels.points[i].x >= middle.x;

                wheels.front = (i < 2) == ahead ? 1F : -1F;
                wheels.left = (i % 2 == 0) == onPlus ? 1F : -1F;

                break;
            }
        }

        int[] partner = {1, 0, 3, 2};
        float halfWidth = (wheels.footMax.x - wheels.footMin.x) / 2F;
        float halfLength = (wheels.footMax.z - wheels.footMin.z) / 2F;

        for (int i = 0; i < 4; i++)
        {
            if (found[i])
            {
                continue;
            }

            if (found[partner[i]])
            {
                Vector3f other = wheels.points[partner[i]];

                wheels.points[i] = new Vector3f(2F * middle.x - other.x, other.y, other.z);
            }
            else
            {
                float side = (i % 2 == 0 ? 1F : -1F) * wheels.left;
                float row = (i < 2 ? 1F : -1F) * wheels.front;

                wheels.points[i] = new Vector3f(middle.x + side * halfWidth * 0.8F, wheels.footMin.y, middle.z + row * halfLength * 0.65F);
            }
        }

        for (Vector3f point : wheels.points)
        {
            wheels.middle.add(point);
        }

        wheels.middle.mul(0.25F);

        WHEELS.put(form, new Object[] {model, key, wheels});

        return wheels;
    }

    public static List<ValueVehicleParts.Part> parts(ModelForm form)
    {
        List<ValueVehicleParts.Part> own = form.vehicleParts.getAllTyped();

        if (!own.isEmpty())
        {
            return own;
        }

        ModelInstance instance = ModelFormRenderer.getModel(form);
        Object key = instance == null ? null : instance.model;
        Object[] guessed = GUESSED.get(form);

        if (guessed != null && guessed[0] == key)
        {
            @SuppressWarnings("unchecked")
            List<ValueVehicleParts.Part> list = (List<ValueVehicleParts.Part>) guessed[1];

            return list;
        }

        List<ValueVehicleParts.Part> list = new ArrayList<>();

        if (key != null)
        {
            Model model = getModel(form);
            Map<String, String> parents = new HashMap<>();

            if (model != null)
            {
                for (ModelGroup group : model.getAllGroups())
                {
                    if (group.parent != null)
                    {
                        parents.put(group.id, group.parent.id);
                    }
                }
            }

            for (Map.Entry<String, Integer> entry : VehicleBoneDetector.detectParts(FormUtilsClient.getBones(form), parents::get).entrySet())
            {
                ValueVehicleParts.Part part = new ValueVehicleParts.Part("");
                int axis = entry.getValue();

                part.bone.set(entry.getKey());
                part.axis.set(axis);
                part.angle.set(openingSign(model, form, entry.getKey(), axis) * (axis == ValueVehicleParts.AXIS_PITCH ? 60F : 75F));
                list.add(part);
            }
        }

        list = Collections.unmodifiableList(list);
        GUESSED.put(form, new Object[] {key, list});

        return list;
    }

    public static Vector3f boneOrigin(IEntity entity, ModelForm form, String bone, float transition, double cx, double cy, double cz)
    {
        if (bone == null || bone.isEmpty())
        {
            return null;
        }

        MatrixCache cache = FormFrameCache.collect(null, form, entity, transition);
        Matrix4f matrix = cache.has(bone) ? cache.get(bone).matrix() : null;

        if (matrix == null)
        {
            return null;
        }

        return FilmMatrices.getMatrixForRenderWithRotation(entity, cx, cy, cz, transition).mul(matrix).getTranslation(new Vector3f());
    }

    public static Model getModel(ModelForm form)
    {
        ModelInstance instance = ModelFormRenderer.getModel(form);

        return instance != null && instance.model instanceof Model model ? model : null;
    }

    public static boolean bounds(Model model, String bone, Vector3f min, Vector3f max)
    {
        ModelGroup group = model == null || bone == null ? null : model.getGroup(bone);

        if (group == null)
        {
            return false;
        }

        min.set(Float.POSITIVE_INFINITY);
        max.set(Float.NEGATIVE_INFINITY);

        return union(group, min, max);
    }

    private static boolean union(ModelGroup group, Vector3f min, Vector3f max)
    {
        Vector3f a = new Vector3f();
        Vector3f b = new Vector3f();
        boolean any = false;

        if (group.getGeometryBounds(a, b))
        {
            min.min(a);
            max.max(b);
            any = true;
        }

        for (ModelGroup child : group.children)
        {
            any |= union(child, min, max);
        }

        return any;
    }

    public static boolean modelBounds(Model model, Vector3f min, Vector3f max)
    {
        min.set(Float.POSITIVE_INFINITY);
        max.set(Float.NEGATIVE_INFINITY);

        boolean any = false;

        if (model == null)
        {
            return false;
        }

        for (ModelGroup group : model.getAllGroups())
        {
            if (group.parent == null)
            {
                any |= union(group, min, max);
            }
        }

        return any;
    }

    public static Vector3f center(Model model, ModelForm form)
    {
        Vector3f min = new Vector3f(Float.POSITIVE_INFINITY);
        Vector3f max = new Vector3f(Float.NEGATIVE_INFINITY);
        boolean any = !form.boneBody.get().isEmpty() && bounds(model, form.boneBody.get(), min, max);

        if (!any && model != null)
        {
            for (ModelGroup group : model.getAllGroups())
            {
                if (group.parent == null)
                {
                    any |= union(group, min, max);
                }
            }
        }

        return any ? min.add(max).mul(0.5F) : new Vector3f();
    }

    public static float openingSign(Model model, ModelForm form, String bone, int axis)
    {
        ModelGroup group = model == null ? null : model.getGroup(bone);
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();

        if (group == null || !bounds(model, bone, min, max))
        {
            return 1F;
        }

        Vector3f pivot = group.initial.translate;
        Vector3f middle = center(model, form);
        Vector3f arm = new Vector3f(min).add(max).mul(0.5F).sub(pivot);
        float best = Float.NEGATIVE_INFINITY;
        float sign = 1F;

        for (float s : new float[] {1F, -1F})
        {
            float angle = MathUtils.toRad(40F * s);
            Quaternionf rotation = axis == ValueVehicleParts.AXIS_PITCH ? new Quaternionf().rotationX(angle) : new Quaternionf().rotationY(-angle);
            Vector3f moved = rotation.transform(new Vector3f(arm)).add(pivot);
            float score = axis == ValueVehicleParts.AXIS_PITCH ? moved.y : Math.abs(moved.x - middle.x);

            if (score > best)
            {
                best = score;
                sign = s;
            }
        }

        return sign;
    }

    public static Vector3f seat(Model model, ModelForm form, String door)
    {
        Vector3f min = new Vector3f();
        Vector3f max = new Vector3f();

        if (!bounds(model, door, min, max))
        {
            return null;
        }

        Vector3f middle = center(model, form);
        Vector3f c = new Vector3f(min).add(max).mul(0.5F);

        return new Vector3f(middle.x + (c.x - middle.x) * 0.45F, min.y + (max.y - min.y) * 0.3F, c.z);
    }

    public static Matrix4f toWorld(IEntity entity, ModelForm form, String bone, float transition, double cx, double cy, double cz)
    {
        Model model = getModel(form);
        ModelGroup group = model == null || bone == null || bone.isEmpty() ? null : model.getGroup(bone);
        MatrixCache cache = FormFrameCache.collect(null, form, entity, transition);
        Matrix4f matrix = cache.get(group == null ? "" : bone).matrix();

        if (matrix == null)
        {
            return null;
        }

        Matrix4f world = FilmMatrices.getMatrixForRenderWithRotation(entity, cx, cy, cz, transition).mul(matrix);

        world.rotateY(MathUtils.PI);

        if (group != null)
        {
            Vector3f pivot = group.initial.translate;

            world.translate(-pivot.x / 16F, -pivot.y / 16F, -pivot.z / 16F);
        }

        return world.scale(1F / 16F);
    }

    public static Vector3f transform(Matrix4f matrix, Vector3f pixel)
    {
        Vector4f point = matrix.transform(new Vector4f(pixel, 1F));

        return new Vector3f(point.x, point.y, point.z);
    }

    public static float rayBox(Matrix4f matrix, Vector3f direction, Vector3f min, Vector3f max)
    {
        Matrix4f inverse = new Matrix4f(matrix).invert();
        Vector4f o = inverse.transform(new Vector4f(0F, 0F, 0F, 1F));
        Vector4f d = inverse.transform(new Vector4f(direction, 0F));
        float near = Float.NEGATIVE_INFINITY;
        float far = Float.POSITIVE_INFINITY;
        float[] origin = {o.x, o.y, o.z};
        float[] dir = {d.x, d.y, d.z};
        float[] lo = {min.x, min.y, min.z};
        float[] hi = {max.x, max.y, max.z};

        for (int i = 0; i < 3; i++)
        {
            if (Math.abs(dir[i]) < 1.0E-6F)
            {
                if (origin[i] < lo[i] || origin[i] > hi[i])
                {
                    return -1F;
                }

                continue;
            }

            float t1 = (lo[i] - origin[i]) / dir[i];
            float t2 = (hi[i] - origin[i]) / dir[i];

            near = Math.max(near, Math.min(t1, t2));
            far = Math.min(far, Math.max(t1, t2));
        }

        if (far < Math.max(near, 0F))
        {
            return -1F;
        }

        return Math.max(near, 0F);
    }

    public static float raySphere(Vector3f point, Vector3f direction, float radius)
    {
        float t = point.dot(direction);

        if (t < 0F)
        {
            return -1F;
        }

        float distance = new Vector3f(direction).mul(t).distance(point);

        return distance <= radius ? t : -1F;
    }
}
