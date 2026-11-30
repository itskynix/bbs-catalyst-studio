package mchorse.bbs_mod.physics.client.scene;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import mchorse.bbs_mod.BBSModClient;
import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import mchorse.bbs_mod.physics.engine.JoltEngine;
import mchorse.bbs_mod.physics.forms.PhysicsForms;
import mchorse.bbs_mod.physics.actions.ImpulseActionClip;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public class FilmScenes
{
    private static final Map<BaseFilmController, FilmScene> SCENES = new IdentityHashMap<>();
    private static final Map<String, FilmScene.Recording> RETAINED = new java.util.HashMap<>();

    private static ScenePoses poses;
    private static WeakReference<Film> posesFilm = new WeakReference<>(null);

    private static SceneHandover handover;

    private static boolean manual(BaseFilmController controller)
    {
        return controller instanceof mchorse.bbs_mod.ui.film.controller.FilmEditorController
            && BBSPhysicsSettings.manualCalculation != null && BBSPhysicsSettings.manualCalculation.get();
    }

    private static final Set<BaseFilmController> EMPTY = Collections.newSetFromMap(new IdentityHashMap<>());

    private static final Set<BaseFilmController> FAILED = Collections.newSetFromMap(new IdentityHashMap<>());

    private static long frameStarted;
    private static long frameSpent;

    private static long frameAverage;
    private static boolean lowFps;

    private static final long LOW_FPS_FRAME = 50_000_000L;
    private static final long RECOVERED_FRAME = 36_000_000L;

    private static final List<WeakReference<Film>> WATCHED = new ArrayList<>();

    private static final long FRAME = 16_666_667L;

    private static final long FRAMES_GONE = 250_000_000L;

    private static final long MAX_BUDGET = 50_000_000L;

    private FilmScenes()
    {}

    private static boolean isEnabled()
    {
        return BBSPhysicsSettings.enabled != null && BBSPhysicsSettings.enabled.get() && JoltEngine.available();
    }

    public static void onSetup(BaseFilmController controller)
    {
        if (manual(controller) && controller.film != null)
        {
            for (var entry : SCENES.entrySet())
            {
                if (manual(entry.getKey()) && sameFilm(entry.getKey().film, controller.film))
                    RETAINED.putIfAbsent(controller.film.getId(), entry.getValue().recording());
            }
        }
        else if (controller.film != null)
        {
            for (var entry : SCENES.entrySet())
            {
                if (entry.getKey() != controller && entry.getKey().film == controller.film && !manual(entry.getKey()))
                {
                    handOver(entry.getValue());
                }
            }
        }
        drop(controller);
        dropOthersOf(controller);
    }

    private static void handOver(FilmScene scene)
    {
        try
        {
            SceneHandover given = scene.handOver();

            if (handover != null)
            {
                handover.release();
            }

            handover = given;
        }
        catch (Throwable e)
        {
            if (handover != null)
            {
                handover.release();
            }

            handover = null;

            BBSPhysics.LOGGER.error("A physics scene could not hand its recording over; the next one records the film from the start.", e);
        }
    }

    private static void create(BaseFilmController controller)
    {
        SceneHandover given = null;

        if (handover != null && handover.film == controller.film)
        {
            given = handover;
            handover = null;
        }

        try
        {
            build(controller, manual(controller) ? null : given);
        }
        finally
        {
            if (given != null)
            {
                given.release();
            }
        }
    }

    private static void build(BaseFilmController controller, SceneHandover given)
    {
        try
        {
            dropOthersOf(controller);

            if (!hasSimulation(controller.film))
            {
                EMPTY.add(controller);
                return;
            }

            if (!isEnabled())
            {
                FAILED.add(controller);
                return;
            }

            FilmScene scene = new FilmScene(controller,
                manual(controller) ? RETAINED.get(controller.film.getId()) : null, given);

            SCENES.put(controller, scene);
            watch(controller.film);

            BBSPhysics.LOGGER.info("Physics scene is up for film \"{}\": {} bodies around ({}, {}, {}), on world collision from {} blocks.",
                controller.film == null ? "?" : controller.film.getId(),
                scene.getWorld().getBodyCount(),
                scene.getOriginX(), scene.getOriginY(), scene.getOriginZ(),
                scene.getWorldBoxes());
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.error("Failed to build a physics scene for a film, it will play without physics.", e);

            fail(controller);
        }
    }

    public static void onTick(BaseFilmController controller, int tick)
    {
        if (controller instanceof mchorse.bbs_mod.ui.film.controller.FilmEditorController
            && !manual(controller) && controller.film != null)
            RETAINED.remove(controller.film.getId());
        if (BBSPhysicsSettings.enabled == null || !BBSPhysicsSettings.enabled.get())
        {
            drop(controller);

            return;
        }

        FilmScene scene = SCENES.get(controller);

        if (scene == null)
        {
            if (FAILED.contains(controller) || EMPTY.contains(controller))
            {
                return;
            }

            create(controller);

            scene = SCENES.get(controller);

            if (scene == null)
            {
                return;
            }
        }

        else if (scene.needsRebuild())
        {
            onSetup(controller);
            create(controller);

            scene = SCENES.get(controller);

            if (scene == null)
            {
                return;
            }
        }

        try
        {
            scene.tick(tick, paced(), exporting());
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.error("A physics scene failed to reach tick {} and was dropped.", tick, e);

            fail(controller);
        }
    }

    public static void onFrame()
    {
        long now = System.nanoTime();
        long interval = frameStarted == 0 ? FRAME : now - frameStarted;
        long other = Math.max(1_000_000L, Math.min(100_000_000L, interval - frameSpent));

        frameStarted = now;
        frameSpent = 0;

        if (interval < FRAMES_GONE)
        {
            frameAverage = frameAverage == 0L ? interval : (frameAverage * 15L + interval) / 16L;
            lowFps = lowFps ? frameAverage > RECOVERED_FRAME : frameAverage > LOW_FPS_FRAME;
        }

        if (SCENES.isEmpty() || !isEnabled())
        {
            CHANGED_BLOCKS.clear();

            return;
        }

        flushChangedBlocks();

        boolean exporting = exporting();
        List<Map.Entry<BaseFilmController, FilmScene>> scenes = new ArrayList<>(SCENES.entrySet());

        for (Map.Entry<BaseFilmController, FilmScene> entry : scenes)
        {
            entry.getValue().updateLoad(lowFps, now);
        }

        scenes.sort(Comparator.comparing((Map.Entry<BaseFilmController, FilmScene> entry) -> entry.getValue().demand()).reversed());

        long deadline = 0L;

        for (Map.Entry<BaseFilmController, FilmScene> entry : scenes)
        {
            FilmScene scene = entry.getValue();

            try
            {
                if (exporting)
                {
                    scene.recordCursor();

                    continue;
                }

                FilmScene.Demand demand = scene.demand();

                if (demand == FilmScene.Demand.NONE)
                {
                    scene.land();

                    continue;
                }

                if (deadline == 0L)
                {
                    deadline = now + budget(demand, scene.isEditor(), scene.isEditing(), scene.isHeavy(), other);
                }

                scene.advance(deadline);
            }
            catch (Throwable e)
            {
                BBSPhysics.LOGGER.error("A physics scene failed while recording and was dropped.", e);

                fail(entry.getKey());
            }
        }

        frameSpent = System.nanoTime() - now;
    }

    static long budget(FilmScene.Demand demand, boolean editor, boolean editing, boolean heavy, long other)
    {
        double share;
        double floor;
        long frame;

        switch (demand)
        {
            case REQUESTED ->
            {
                share = 0.75D;
                floor = 0.24D;
                frame = 66_000_000L;
            }
            case CATCH_UP ->
            {
                share = !editor ? 0.35D : editing ? (heavy ? 0.24D : 0.45D) : 0.6D;
                floor = 0.24D;
                frame = 33_000_000L;
            }
            case BACKGROUND ->
            {
                share = editor ? 0.4D : 0.1D;
                floor = 0.08D;
                frame = 33_000_000L;
            }
            default ->
            {
                return 0L;
            }
        }

        long wanted = Math.min((long) (other * share / (1D - share)), frame - other);
        long least = (long) (other * floor / (1D - floor));

        return Math.min(MAX_BUDGET, Math.max(wanted, least));
    }

    private static boolean paced()
    {
        return frameStarted != 0L && System.nanoTime() - frameStarted < FRAMES_GONE;
    }

    private static boolean exporting()
    {
        try
        {
            return BBSModClient.getVideoRecorder().isRecording();
        }
        catch (Throwable e)
        {
            return false;
        }
    }

    public static void onFilmEdited(BaseValue value)
    {
        if (value == null)
        {
            return;
        }

        Film film = SceneEdits.filmOf(value);

        if (film == null || (value != film && !SceneEdits.matters(value.getPath().strings)))
        {
            return;
        }

        onFilmEdited(film, List.of(value));
    }

    public static void onFilmEdited(Film film, List<BaseValue> values)
    {
        boolean significant = false;
        boolean impulseEdit = true;
        for (BaseValue value : values)
        {
            if (value != film && !SceneEdits.matters(value.getPath().strings)) continue;
            significant = true;
            impulseEdit &= isImpulseEdit(film, value);
        }
        if (!significant) return;

        FAILED.removeIf(controller -> sameFilm(controller.film, film));
        EMPTY.removeIf(controller -> sameFilm(controller.film, film));

        Iterator<Map.Entry<BaseFilmController, FilmScene>> scenes = SCENES.entrySet().iterator();
        boolean followed = false;

        while (scenes.hasNext())
        {
            Map.Entry<BaseFilmController, FilmScene> entry = scenes.next();
            Film other = entry.getKey().film;

            if (sameFilm(other, film))
            {
                if (manual(entry.getKey()) || hasSimulation(other))
                {
                    entry.getValue().edited(film, values, impulseEdit);
                    followed = true;
                }
                else
                {
                    BaseFilmController controller = entry.getKey();
                    entry.getValue().close();
                    scenes.remove();
                    EMPTY.add(controller);
                }
            }
        }

        if (!followed)
        {
            editedUnfollowed(film, values);
        }
    }

    static ScenePoses posesFor(Film film)
    {
        if (film == null)
        {
            return new ScenePoses();
        }

        if (poses == null || posesFilm.get() != film)
        {
            poses = new ScenePoses();
            posesFilm = new WeakReference<>(film);
        }

        return poses;
    }

    private static void editedUnfollowed(Film film, List<BaseValue> values)
    {
        boolean keeping = poses != null && posesFilm.get() == film;

        if (handover != null && handover.film == film)
        {
            for (BaseValue value : values)
            {
                SceneChanges.Change change = handover.edited(film, value);

                if (keeping)
                {
                    poses.edited(change);
                }
            }

            return;
        }

        if (!keeping)
        {
            return;
        }

        for (BaseValue value : values)
        {
            poses.edited(SceneChanges.classify(film, value));
        }
    }

    private static boolean isImpulseEdit(Film film, BaseValue value)
    {
        for (BaseValue parent = value; parent != null && parent != film; parent = parent.getParent())
        {
            if (parent instanceof ImpulseActionClip)
            {
                return true;
            }
        }

        return false;
    }

    private static void watch(Film film)
    {
        if (film == null)
        {
            return;
        }

        WATCHED.removeIf((reference) -> reference.get() == null);

        for (WeakReference<Film> reference : WATCHED)
        {
            if (reference.get() == film)
            {
                return;
            }
        }

        WATCHED.add(new WeakReference<>(film));
        film.postCallback((value, flag) -> onLiveEdit(value));
    }

    private static void onLiveEdit(BaseValue value)
    {
        if (value == null || (SCENES.isEmpty() && poses == null && handover == null))
        {
            return;
        }

        Film film = SceneEdits.filmOf(value);

        if (film == null)
        {
            return;
        }

        boolean followed = false;

        for (Map.Entry<BaseFilmController, FilmScene> entry : new ArrayList<>(SCENES.entrySet()))
        {
            if (!sameFilm(entry.getKey().film, film))
            {
                continue;
            }

            followed = true;

            try
            {
                entry.getValue().edited(film, List.of(value), isImpulseEdit(film, value));
            }
            catch (Throwable e)
            {
                BBSPhysics.LOGGER.error("A physics scene failed to follow an edit and was dropped.", e);

                fail(entry.getKey());
            }
        }

        if (!followed)
        {
            editedUnfollowed(film, List.of(value));
        }
    }

    public static void onRender(BaseFilmController controller, WorldRenderContext context)
    {
        FilmScene scene = SCENES.get(controller);

        if (scene == null || BBSPhysicsSettings.debug == null || !BBSPhysicsSettings.debug.get() || !isEnabled())
        {
            return;
        }

        try
        {
            SceneDebugRenderer.render(scene, context);
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.error("A physics scene failed to draw its debug overlay and was dropped.", e);

            fail(controller);
        }
    }

    public static void requestCalculation(BaseFilmController controller)
    {
        if (controller == null || !isEnabled()) return;
        if (controller.film != null) RETAINED.remove(controller.film.getId());
        drop(controller);
        dropOthersOf(controller);
        create(controller);
        FilmScene scene = SCENES.get(controller);
        if (scene != null) scene.requestCalculation(controller.getTick());
    }

    public static FilmScene get(BaseFilmController controller)
    {
        return controller == null ? null : SCENES.get(controller);
    }

    public static SceneStatus getStatus(BaseFilmController controller)
    {
        FilmScene scene = controller == null ? null : SCENES.get(controller);

        return scene == null ? null : scene.getStatus();
    }

    public static SceneStatus getStatus(Film film)
    {
        if (film == null)
        {
            return null;
        }

        FilmScene byId = null;

        for (Map.Entry<BaseFilmController, FilmScene> entry : SCENES.entrySet())
        {
            BaseFilmController controller = entry.getKey();

            if (controller.film == film)
            {
                return entry.getValue().getStatus();
            }

            if (controller.film != null && controller.film.getId().equals(film.getId()))
            {
                byId = entry.getValue();
            }
        }

        return byId == null ? null : byId.getStatus();
    }

    public static void onShutdown(BaseFilmController controller)
    {
        if (handover != null && handover.film == controller.film)
        {
            handover.release();
            handover = null;
        }

        if (manual(controller) && controller.film != null) RETAINED.remove(controller.film.getId());
        drop(controller);
    }

    private static void drop(BaseFilmController controller)
    {
        FilmScene scene = SCENES.remove(controller);

        if (scene != null)
        {
            scene.close();
        }

        FAILED.remove(controller);
        EMPTY.remove(controller);
    }

    private static void fail(BaseFilmController controller)
    {
        drop(controller);

        FAILED.add(controller);
    }

    private static void dropOthersOf(BaseFilmController controller)
    {
        if (controller.film == null)
        {
            return;
        }

        String filmId = controller.film.getId();

        SCENES.entrySet().removeIf((entry) ->
        {
            BaseFilmController other = entry.getKey();
            boolean stale = isStale(controller, filmId, other);

            if (stale)
            {
                entry.getValue().close();
            }

            return stale;
        });

        FAILED.removeIf((other) -> isStale(controller, filmId, other));
        EMPTY.removeIf((other) -> isStale(controller, filmId, other));
    }

    private static boolean hasSimulation(Film film)
    {
        if (film != null)
        {
            for (Replay replay : film.replays.getList())
            {
                if (replay.enabled.get() && PhysicsForms.isSimulatedTree(replay.form.get()))
                {
                    return true;
                }
            }
        }

        return false;
    }

    private static boolean sameFilm(Film other, Film film)
    {
        return other == film || other != null && other.getId().equals(film.getId());
    }

    private static boolean isStale(BaseFilmController controller, String filmId, BaseFilmController other)
    {
        return other != controller && other.film != null && filmId.equals(other.film.getId());
    }

    public static void clear()
    {
        Iterator<FilmScene> it = SCENES.values().iterator();

        while (it.hasNext())
        {
            it.next().close();
            it.remove();
        }

        FAILED.clear();
        EMPTY.clear();
        RETAINED.clear();
        poses = null;
        posesFilm = new WeakReference<>(null);

        if (handover != null)
        {
            handover.release();
        }

        handover = null;
    }

    public static int applyActive(String filmId, ActiveSceneState.Event event)
    {
        int taken = 0;

        for (FilmScene scene : SCENES.values())
        {
            Film film = scene.getFilm();

            if (scene.isEditor() || film == null || (!filmId.isEmpty() && !filmId.equals(film.getId())))
            {
                continue;
            }

            int tick = Math.max(0, scene.getFilmTick());

            scene.getActiveState().add(tick, event);
            scene.invalidateFrom(tick, false);
            taken += 1;
        }

        return taken;
    }

    private static final java.util.Set<Long> CHANGED_BLOCKS = new java.util.LinkedHashSet<>();
    private static int editGeneration;

    public static void blockChanged(net.minecraft.world.World world, net.minecraft.util.math.BlockPos pos, net.minecraft.block.BlockState before, net.minecraft.block.BlockState after)
    {
        if (before == after || SCENES.isEmpty())
        {
            return;
        }

        if (before.getCollisionShape(world, pos).isEmpty() && after.getCollisionShape(world, pos).isEmpty())
        {
            return;
        }

        CHANGED_BLOCKS.add(pos.asLong());
    }

    private static void flushChangedBlocks()
    {
        if (CHANGED_BLOCKS.isEmpty())
        {
            return;
        }

        List<net.minecraft.util.math.BlockPos> changed = new ArrayList<>(CHANGED_BLOCKS.size());

        for (long pos : CHANGED_BLOCKS)
        {
            changed.add(net.minecraft.util.math.BlockPos.fromLong(pos));
        }

        CHANGED_BLOCKS.clear();
        editGeneration += 1;

        net.minecraft.world.World world = net.minecraft.client.MinecraftClient.getInstance().world;

        for (FilmScene scene : SCENES.values())
        {
            try
            {
                scene.worldEdited(world, changed, editGeneration);
            }
            catch (Throwable e)
            {
                BBSPhysics.LOGGER.error("A physics scene failed to take in a change of the world.", e);
            }
        }
    }

    public static boolean isLowFps()
    {
        return lowFps;
    }

    public static int getSceneCount()
    {
        return SCENES.size();
    }
}
