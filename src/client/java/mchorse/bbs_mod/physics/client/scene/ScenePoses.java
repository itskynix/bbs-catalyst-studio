package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import org.joml.Matrix4f;
import mchorse.bbs_mod.physics.chain.FormChains;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

final class ScenePoses
{
    static final long MAX_BYTES = 128L << 20;

    private static final long OVERHEAD = 64;

    private final Map<String, Actor> actors = new HashMap<>();
    private final long maxBytes;
    private long bytes;

    ScenePoses()
    {
        this(MAX_BYTES);
    }

    ScenePoses(long maxBytes)
    {
        this.maxBytes = maxBytes;
    }

    Actor actor(Replay replay, Form root, boolean check)
    {
        if (replay == null || root == null)
        {
            return null;
        }

        List<Object> models = models(root);

        if (models == null)
        {
            return null;
        }

        Actor actor = this.entry(replay.getId());

        if (check || actor.signature == null)
        {
            actor.check(signature(replay), models);
        }
        else if (!Actor.sameModels(models, actor.models))
        {
            actor.forget();
            actor.check(signature(replay), models);
        }

        return actor;
    }

    Actor entry(String id)
    {
        return this.actors.computeIfAbsent(id, (key) -> new Actor());
    }

    void edited(SceneChanges.Change change)
    {
        switch (change.poses())
        {
            case STAND -> {}
            case ALL -> this.clear();
            case FROM -> this.ifKept(change.replay(), (actor) -> actor.truncate(change.tick()));
            case FORM -> this.ifKept(change.replay(), (actor) -> actor.check(signature(change.replay()), actor.models));
            case REPLAY -> this.ifKept(change.replay(), Actor::forget);
        }
    }

    private void ifKept(Replay replay, Consumer<Actor> action)
    {
        Actor actor = replay == null ? null : this.actors.get(replay.getId());

        if (actor != null)
        {
            action.accept(actor);
        }
        else if (replay == null)
        {
            this.clear();
        }
    }

    void clear()
    {
        for (Actor actor : this.actors.values())
        {
            actor.forget();
        }

        this.actors.clear();
    }

    long bytes()
    {
        return this.bytes;
    }

    static MapType signature(Replay replay)
    {
        MapType data = new MapType();

        for (BaseValue value : replay.getAll())
        {
            String id = value.getId();

            if (value == replay.keyframes || value == replay.properties || value == replay.actions
                || isPhysics(id) || SceneEdits.isCosmeticReplayValue(id))
            {
                continue;
            }

            if (value == replay.form)
            {
                Form form = replay.form.get();

                data.put(id, form == null ? new MapType() : withoutPhysics(FormUtils.toData(form)));
            }
            else
            {
                data.put(id, value.toData());
            }
        }

        return data;
    }

    static BaseType withoutPhysics(BaseType data)
    {
        if (data instanceof MapType map)
        {
            for (String key : new ArrayList<>(map.keys()))
            {
                if (isPhysics(key))
                {
                    map.remove(key);
                }
                else
                {
                    withoutPhysics(map.get(key));
                }
            }
        }
        else if (data instanceof ListType list)
        {
            for (BaseType element : list.elements)
            {
                withoutPhysics(element);
            }
        }

        return data;
    }

    static boolean isPhysics(String id)
    {
        return id != null && id.startsWith("bbs_physics:") && !id.equals(FormChains.KEY);
    }

    private static List<Object> models(Form root)
    {
        List<Object> models = new ArrayList<>();
        boolean[] missing = {false};

        FormTreeWalk.walk(root, (form, path, anchor) ->
        {
            if (form instanceof ModelForm model)
            {
                Object instance = ModelFormRenderer.getModel(model);

                if (instance == null)
                {
                    missing[0] = true;
                }

                models.add(instance);
            }

            return true;
        });

        return missing[0] ? null : models;
    }

    final class Actor
    {
        private MapType signature;
        private List<Object> models;
        private final ArrayList<Pose> ticks = new ArrayList<>();

        private String[] paths;

        private void check(MapType signature, List<Object> models)
        {
            if (!signature.equals(this.signature) || !sameModels(models, this.models))
            {
                this.forget();
            }

            this.signature = signature;
            this.models = models;
        }

        Pose get(int tick)
        {
            return tick >= 0 && tick < this.ticks.size() ? this.ticks.get(tick) : null;
        }

        void put(int tick, MatrixCache matrices, Matrix4f actorWorld, String[] frames, Matrix4f[] parentFrames)
        {
            if (tick < 0 || this.get(tick) != null)
            {
                return;
            }

            Pose pose = Pose.of(matrices, actorWorld, frames, parentFrames, this.paths);

            if (ScenePoses.this.bytes + pose.bytes > ScenePoses.this.maxBytes)
            {
                return;
            }

            while (this.ticks.size() <= tick)
            {
                this.ticks.add(null);
            }

            this.ticks.set(tick, pose);
            this.paths = pose.paths;
            ScenePoses.this.bytes += pose.bytes;
        }

        void truncate(int tick)
        {
            for (int i = this.ticks.size() - 1; i >= Math.max(0, tick); i--)
            {
                Pose pose = this.ticks.remove(i);

                if (pose != null)
                {
                    ScenePoses.this.bytes -= pose.bytes;
                }
            }
        }

        void forget()
        {
            this.truncate(0);
            this.signature = null;
        }

        static boolean sameModels(List<Object> a, List<Object> b)
        {
            if (a == null || b == null || a.size() != b.size())
            {
                return false;
            }

            for (int i = 0; i < a.size(); i++)
            {
                if (a.get(i) != b.get(i))
                {
                    return false;
                }
            }

            return true;
        }
    }

    static final class Pose
    {
        final String[] paths;
        private final float[] matrices;
        private final float[] actorWorld = new float[16];
        final String[] frames;
        private final float[] parentFrames;
        private final long bytes;

        private Pose(String[] paths, float[] matrices, String[] frames, float[] parentFrames)
        {
            this.paths = paths;
            this.matrices = matrices;
            this.frames = frames;
            this.parentFrames = parentFrames;
            this.bytes = OVERHEAD * 4 + 4L * (matrices.length + parentFrames.length + 16);
        }

        static Pose of(MatrixCache matrices, Matrix4f actorWorld, String[] frames, Matrix4f[] parentFrames, String[] previous)
        {
            List<String> present = new ArrayList<>();

            for (String path : matrices.keySet())
            {
                if (matrices.get(path).matrix() != null)
                {
                    present.add(path);
                }
            }

            String[] paths = present.toArray(new String[0]);

            Arrays.sort(paths);

            if (Arrays.equals(paths, previous))
            {
                paths = previous;
            }

            float[] data = new float[paths.length * 16];

            for (int i = 0; i < paths.length; i++)
            {
                matrices.get(paths[i]).matrix().get(data, i * 16);
            }

            float[] parents = new float[frames.length * 16];

            for (int i = 0; i < frames.length; i++)
            {
                parentFrames[i].get(parents, i * 16);
            }

            Pose pose = new Pose(paths, data, frames, parents);

            actorWorld.get(pose.actorWorld, 0);

            return pose;
        }

        MatrixCache matrices()
        {
            MatrixCache cache = new MatrixCache();

            for (int i = 0; i < this.paths.length; i++)
            {
                cache.put(this.paths[i], new Matrix4f().set(this.matrices, i * 16), null);
            }

            return cache;
        }

        void actorWorld(Matrix4f into)
        {
            into.set(this.actorWorld, 0);
        }

        void parentFrame(int index, Matrix4f into)
        {
            into.set(this.parentFrames, index * 16);
        }
    }
}
