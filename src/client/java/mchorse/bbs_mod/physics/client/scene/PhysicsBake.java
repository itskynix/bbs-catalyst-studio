package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.cubic.ModelInstance;
import mchorse.bbs_mod.cubic.data.model.Model;
import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.tracks.TrackId;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.MathUtils;
import mchorse.bbs_mod.utils.joml.Matrices;
import mchorse.bbs_mod.utils.keyframes.Keyframe;
import mchorse.bbs_mod.utils.keyframes.KeyframeChannel;
import mchorse.bbs_mod.utils.keyframes.factories.IKeyframeFactory;
import mchorse.bbs_mod.utils.keyframes.factories.KeyframeFactories;
import mchorse.bbs_mod.utils.pose.Pose;
import mchorse.bbs_mod.utils.pose.PoseTransform;
import mchorse.bbs_mod.utils.pose.Transform;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollPoseApplier;
import mchorse.bbs_mod.physics.forms.IPhysicsForm;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.ragdoll.FormRagdolls;
import mchorse.bbs_mod.physics.ragdoll.RagdollState;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

public final class PhysicsBake
{
    public record Result(int ticks, int keys, int channels)
    {}

    private final Film film;
    private final Replay replay;
    private final String formPath;

    private int tick;
    private int local;

    private final Map<ModelForm, String> models = new LinkedHashMap<>();

    private final Map<String, Track> staged = new LinkedHashMap<>();

    private static final class Track
    {
        final IKeyframeFactory<?> factory;
        final TreeMap<Integer, Transform> values = new TreeMap<>();
        final Set<Integer> simulated = new HashSet<>();

        Track(IKeyframeFactory<?> factory)
        {
            this.factory = factory;
        }
    }

    private final Map<String, KeyframeChannel> existing = new HashMap<>();

    private final Set<String> baked = new LinkedHashSet<>();

    private Form anchorRoot;
    private Matrix4f anchorCorrection;
    private boolean rootBody;

    void anchorFrame(Form root, Matrix4f correction)
    {
        this.anchorRoot = root;
        this.anchorCorrection = correction;
    }

    private Transform correctAnchor(Transform value)
    {
        if (this.anchorCorrection == null || this.anchorCorrection.equals(new Matrix4f(), 0.000001F)) return value;
        Matrix4f matrix = new Matrix4f(this.anchorCorrection).mul(value.createMatrix());
        matrix.getTranslation(value.translate);
        matrix.getScale(value.scale);
        value.rotationMode = Transform.RotationMode.QUATERNION;
        matrix.getUnnormalizedRotation(value.quat).normalize();
        return value;
    }

    private int ticks;

    PhysicsBake(Film film, Replay replay, String formPath)
    {
        this.film = film;
        this.replay = replay;
        this.formPath = formPath;
    }

    void at(int tick)
    {
        this.tick = tick;
        this.local = this.replay.getTick(tick);
        this.models.clear();
        this.anchorRoot = null;
        this.anchorCorrection = null;
        this.rootBody = false;
    }

    public void body(Form form, String path, Vector3f position, Quaternionf rotation, float authority)
    {
        if (this.formPath != null && !path.equals(this.formPath))
        {
            return;
        }

        Transform animated = form.transform.get();
        Transform value = new Transform();

        float weight = MathUtils.clamp(1F - authority, 0F, 1F);

        if (weight <= 0F)
        {
            value.copy(animated);
        }
        else
        {
            value.translate.set(animated.translate).lerp(position, weight);
            value.scale.set(animated.scale);
            value.rotationMode = Transform.RotationMode.QUATERNION;
            value.quat.set(animated.createRotation()).slerp(new Quaternionf(rotation).normalize(), weight);
        }

        if (path.isEmpty())
        {
            this.correctAnchor(value);
            this.rootBody = true;
        }
        this.stage(this.transformKey(path), KeyframeFactories.TRANSFORM, value, authority < 1F);
        this.baked.add(path);
    }

    public void bones(ModelForm form, String path)
    {
        if (this.formPath == null || path.equals(this.formPath))
        {
            this.models.put(form, path);
        }
    }

    void finishTick()
    {
        if (this.anchorRoot != null && !this.rootBody)
        {
            Transform value = new Transform();
            value.copy(this.anchorRoot.transform.get());
            this.stage(this.transformKey(""), KeyframeFactories.TRANSFORM, this.correctAnchor(value),
                !this.anchorCorrection.equals(new Matrix4f(), 0.00001F));
        }

        this.ticks++;

        for (Map.Entry<ModelForm, String> entry : this.models.entrySet())
        {
            ModelForm form = entry.getKey();
            ModelInstance instance = ModelFormRenderer.getModel(form);

            if (instance == null || !(instance.model instanceof Model cubic) || !(FormUtilsClient.getRenderer(form) instanceof ModelFormRenderer renderer))
            {
                continue;
            }

            RagdollState ragdoll = FormRagdolls.getState(form);
            RagdollState chain = FormChains.getState(form);
            Pose combined = renderer.getPose();
            Map<ModelGroup, Vector3f> shifts = new HashMap<>();

            for (String id : cubic.getAllGroupKeys())
            {
                ModelGroup group = cubic.getGroup(id);

                if (group != null)
                {
                    shifts.put(group, group.offset == null ? new Vector3f() : new Vector3f(group.offset));
                }
            }

            RagdollPoseApplier.apply(form, instance, 1F);

            for (Map.Entry<ModelGroup, Vector3f> bone : shifts.entrySet())
            {
                ModelGroup group = bone.getKey();
                float weight = Math.max(weight(ragdoll, group.id), weight(chain, group.id));

                if (!has(ragdoll, group.id) && !has(chain, group.id))
                {
                    continue;
                }

                String key = TrackId.bone(entry.getValue(), group.id).toKey();
                PoseTransform old = this.existing(key);
                PoseTransform value = new PoseTransform();

                if (old != null)
                {
                    value.copy(old);
                }

                if (weight > 0F)
                {
                    this.solve(group, combined.get(group.id), old, bone.getValue(), value);
                }

                this.stage(key, KeyframeFactories.POSE_TRANSFORM, value, weight > 0F);
            }

            this.baked.add(entry.getValue());
        }
    }

    private void solve(ModelGroup group, PoseTransform combined, PoseTransform old, Vector3f before, PoseTransform value)
    {
        Vector3f readback = combined == null ? new Vector3f() : combined.getEulerRotation(new Vector3f());

        readback.set((float) Math.toDegrees(readback.x), (float) Math.toDegrees(readback.y), (float) Math.toDegrees(readback.z));

        Quaternionf channels = Matrices.toLocalRotationZYXDegrees(new Vector3f(group.current.rotate).sub(readback));

        Quaternionf base;

        if (combined == null)
        {
            base = new Quaternionf();
        }
        else if (old != null && combined.rotationMode == Transform.RotationMode.EULER && old.rotationMode == Transform.RotationMode.EULER)
        {
            base = Matrices.toLocalRotationZYXRadians(new Vector3f(combined.rotate).sub(old.rotate));
        }
        else
        {
            base = combined.createRotation();

            if (old != null)
            {
                base.mul(old.createRotation().invert());
            }
        }

        Quaternionf key = channels.mul(base).invert().mul(group.evaluatedRotation()).normalize();

        value.rotationMode = Transform.RotationMode.QUATERNION;
        value.quat.set(key);
        value.rotate.set(0F, 0F, 0F);

        Vector3f after = group.offset == null ? new Vector3f() : group.offset;

        value.translate.add(
            -(after.x - before.x) * 16F,
            (after.y - before.y) * 16F,
            (after.z - before.z) * 16F);
    }

    Result write()
    {
        Form root = this.replay.form.get();

        if (root == null)
        {
            return new Result(this.ticks, 0, 0);
        }

        int[] keys = new int[1];

        BaseValue.edit(this.film, (film) ->
        {
            for (Map.Entry<String, Track> entry : this.staged.entrySet())
            {
                Track track = entry.getValue();
                List<List<Integer>> runs = runs(track);

                if (runs.isEmpty())
                {
                    continue;
                }

                KeyframeChannel channel = this.replay.properties.getOrCreate(root, entry.getKey());

                if (channel == null)
                {
                    continue;
                }

                KeyframeChannel merged = new KeyframeChannel(entry.getKey(), channel.getFactory());

                for (Object o : channel.getKeyframes())
                {
                    Keyframe<?> keyframe = (Keyframe<?>) o;

                    if (!inside(runs, keyframe.getTick()))
                    {
                        Keyframe copy = new Keyframe<>(keyframe.getId(), keyframe.getFactory());

                        copy.fromData(keyframe.toData());
                        merged.add(copy);
                    }
                }

                for (List<Integer> run : runs)
                {
                    for (int tick : run)
                    {
                        merged.insert(tick, track.values.get(tick));
                        keys[0]++;
                    }
                }

                merged.sort();
                channel.removeAll();
                channel.copyOver(merged, 0);
            }

            for (String path : this.baked)
            {
                Form form = FormUtils.getForm(root, path);

                if (!(form instanceof IPhysicsForm physics))
                {
                    continue;
                }

                PhysicsForms.setAuthority(form, 1F);

                KeyframeChannel authority = this.channel(FormUtils.getPropertyPath(physics.bbs_physics$getAuthority()));

                if (authority != null)
                {
                    authority.removeAll();
                }
            }

            if (keys[0] > 0 && (this.formPath == null || this.formPath.isEmpty()) && this.baked.contains(""))
            {
                for (var death : this.replay.actions.getClips(mchorse.bbs_mod.physics.actions.DeathActionClip.class))
                    death.baked.set(true);
            }
        });

        return new Result(this.ticks, keys[0], this.staged.size());
    }

    private void stage(String key, IKeyframeFactory<?> factory, Transform value, boolean simulated)
    {
        Track track = this.staged.computeIfAbsent(key, (k) -> new Track(factory));

        track.values.put(this.local, value);

        if (simulated)
        {
            track.simulated.add(this.local);
        }
    }

    private static List<List<Integer>> runs(Track track)
    {
        List<List<Integer>> runs = new ArrayList<>();
        List<Integer> run = null;
        int previous = Integer.MIN_VALUE;

        for (int tick : track.values.keySet())
        {
            boolean kept = track.simulated.contains(tick) || track.simulated.contains(tick - 1) || track.simulated.contains(tick + 1);

            if (!kept)
            {
                continue;
            }

            if (run == null || tick != previous + 1)
            {
                run = new ArrayList<>();
                runs.add(run);
            }

            run.add(tick);
            previous = tick;
        }

        for (List<Integer> each : runs)
        {
            prune(track, each);
        }

        return runs;
    }

    private static void prune(Track track, List<Integer> run)
    {
        if (run.size() < 3)
        {
            return;
        }

        List<Integer> kept = new ArrayList<>(run.size());
        Transform last = track.values.get(run.get(0));

        kept.add(run.get(0));

        for (int i = 1; i < run.size() - 1; i++)
        {
            Transform value = track.values.get(run.get(i));
            Transform next = track.values.get(run.get(i + 1));

            if (same(last, value) && same(value, next))
            {
                continue;
            }

            kept.add(run.get(i));
            last = value;
        }

        kept.add(run.get(run.size() - 1));
        run.clear();
        run.addAll(kept);
    }

    private static boolean inside(List<List<Integer>> runs, float tick)
    {
        for (List<Integer> run : runs)
        {
            if (tick >= run.get(0) && tick <= run.get(run.size() - 1))
            {
                return true;
            }
        }

        return false;
    }

    private static boolean same(Transform a, Transform b)
    {
        return a.translate.distanceSquared(b.translate) < 1e-8F
            && a.scale.distanceSquared(b.scale) < 1e-8F
            && Math.abs(a.createRotation().dot(b.createRotation())) > 1F - 1e-6F;
    }

    private PoseTransform existing(String key)
    {
        KeyframeChannel channel = this.channel(key);

        if (channel == null || channel.isEmpty())
        {
            return null;
        }

        Object value = channel.interpolate(this.local);

        return value instanceof PoseTransform transform ? transform : null;
    }

    private KeyframeChannel channel(String key)
    {
        return this.existing.computeIfAbsent(key, (k) -> this.replay.properties.get(k) instanceof KeyframeChannel channel ? channel : null);
    }

    private String transformKey(String path)
    {
        Form form = FormUtils.getForm(this.replay.form.get(), path);

        return FormUtils.getPropertyPath(form.transform);
    }

    private static boolean has(RagdollState state, String bone)
    {
        return state != null && state.has(bone);
    }

    private static float weight(RagdollState state, String bone)
    {
        return state == null ? 0F : state.getWeight(bone, 1F);
    }
}
