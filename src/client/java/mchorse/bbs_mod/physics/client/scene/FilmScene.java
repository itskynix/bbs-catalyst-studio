package mchorse.bbs_mod.physics.client.scene;

import mchorse.bbs_mod.film.BaseFilmController;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.FilmMatrices;
import mchorse.bbs_mod.film.replays.Replay;
import mchorse.bbs_mod.forms.FormUtilsClient;
import mchorse.bbs_mod.forms.entities.IEntity;
import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.forms.forms.ModelForm;
import mchorse.bbs_mod.forms.forms.utils.Anchor;
import mchorse.bbs_mod.forms.renderers.ModelFormRenderer;
import mchorse.bbs_mod.forms.renderers.utils.MatrixCache;
import mchorse.bbs_mod.settings.values.base.BaseValue;
import mchorse.bbs_mod.utils.Pair;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;
import mchorse.bbs_mod.physics.chain.ChainForm;
import mchorse.bbs_mod.physics.client.ragdoll.RagdollPoseApplier;
import mchorse.bbs_mod.physics.engine.FilmPhysics;
import mchorse.bbs_mod.physics.engine.PhysicsCache;
import mchorse.bbs_mod.physics.engine.PhysicsThreads;
import mchorse.bbs_mod.physics.engine.PhysicsTimeline;
import mchorse.bbs_mod.physics.engine.PhysicsWorld;
import mchorse.bbs_mod.physics.engine.RigMemory;
import mchorse.bbs_mod.physics.forms.FormTreeWalk;
import net.fabricmc.loader.api.FabricLoader;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public class FilmScene implements AutoCloseable
{
    private static final long CATCHUP_BUDGET = 12_000_000L;
    private static final long LOOKAHEAD_BUDGET = 4_000_000L;

    private static final long MIN_PROGRESS = 50_000_000L;

    private static final long IDLE_AFTER_EDIT = 100_000_000L;

    private static final long HEAVY_STEP = 8_000_000L;

    private static final long HEAVY_WAIT = 1_500_000_000L;

    private static final long HEAVY_AFTER = 500_000_000L;
    private static final long LIGHT_AFTER = 2_000_000_000L;

    private static final int LOOKAHEAD_PAST_END = 40;

    private static final int FRESH = Integer.MAX_VALUE;

    private static final double LAUNCH_ABOVE = 1D;

    private static final boolean CHECK_RESUME = FabricLoader.getInstance().isDevelopmentEnvironment()
        || Boolean.getBoolean("bbs_physics.checkResume");

    private PhysicsWorld world;
    private PhysicsTimeline timeline;

    private PhysicsCache cache = new PhysicsCache();

    private SceneCheckpoints checkpoints = new SceneCheckpoints();

    private final SceneChanges changes;

    private boolean verifying;
    private boolean verifyReported;
    private final Map<String, Integer> channelKeys = new java.util.HashMap<>();
    private String channelActor = "";
    private final Recording retained;

    private SceneHandover handover;

    private boolean groundHandedOver;

    private static final int STORED_CHECK = 20;

    private RecordingStore.Stored stored;

    private boolean built;

    private final String worldKey = RecordingStore.worldKey();

    private SceneCheckpoints.Checkpoint initial;

    record Recording(PhysicsCache cache, Map<String, Integer> keys, double x, double y, double z, boolean complete, boolean full, int lostAt) {}

    Recording recording()
    {
        return new Recording(this.cache, Map.copyOf(this.channelKeys), this.originX, this.originY, this.originZ, this.calculationComplete, this.full, this.lostAt);
    }

    void channelActor(String id) { this.channelActor = id; }

    public int addChannel(String key, int floats)
    {
        int channel = this.cache.addChannel(floats);
        this.channelKeys.put(this.channelActor + "/" + key, channel);
        return channel;
    }

    public int addChannel(String key) { return this.addChannel(key, PhysicsCache.FLOATS); }

    private final SceneCast cast;

    private final SceneClips clips = new SceneClips(this);

    private final Map<String, IEntity> entities;

    private final Film film;

    private double originX;
    private double originY;
    private double originZ;

    private final List<SceneBody> bodies = new ArrayList<>();

    private final List<SceneActor> actors = new ArrayList<>();

    private boolean stale;

    private int staleFrom = FRESH;
    private final boolean editor;

    private final ActiveSceneState activeState = new ActiveSceneState();
    private boolean calculationRequested;
    private boolean calculationComplete;
    private int requestedEnd;
    private PhysicsCache impulsePreview;
    private int impulsePreviewTick = -1;

    private long editedAt;

    private boolean heavy;
    private long heavySince;
    private long lightSince;

    private long steppedAt;
    private long stepCost;

    private boolean launched;
    private long launchCost;

    private PhysicsCache staging;

    private boolean launchNoted;

    private long step;

    private int posed;

    private final ScenePoses poses;

    private boolean posesChecked;

    private int shownPrevious = -1;
    private boolean shownJumped = true;

    private Set<String> reach = Set.of();

    private boolean full;

    private int lostAt = -1;

    private float gravity = PhysicsWorld.EARTH_GRAVITY;
    private float speed = 1F;
    private int collisionSteps = PhysicsWorld.COLLISION_STEPS;

    private int filmTick;

    private int drawnTick = -1;

    private boolean teleport;

    private WorldCollider.Window window;

    private final List<Integer> groundBodies = new ArrayList<>();

    private EntityProxies proxies;

    private int lastTicked = -2;

    private final List<double[]> wakes = new ArrayList<>();

    private static com.github.stephengold.joltjni.BroadPhaseLayerFilter anyBroadPhase;
    private static com.github.stephengold.joltjni.ObjectLayerFilter anyObject;

    private final List<ModelForm> awaited = new ArrayList<>(0);

    private final Vector3f probe = new Vector3f();

    public FilmScene(BaseFilmController controller)
    {
        this(controller, null);
    }

    FilmScene(BaseFilmController controller, Recording retained)
    {
        this(controller, retained, null);
    }

    FilmScene(BaseFilmController controller, Recording retained, SceneHandover handover)
    {
        this.retained = retained;
        this.handover = handover;

        if (handover != null)
        {
            handover.taken = true;
        }

        this.changes = handover != null ? handover.changes : new SceneChanges();
        this.editor = controller instanceof mchorse.bbs_mod.ui.film.controller.FilmEditorController;
        this.entities = controller.getEntities();
        this.film = controller.film;
        this.poses = FilmScenes.posesFor(this.film);
        this.cast = new SceneCast(controller);

        boolean built = false;

        try
        {
            this.assemble(controller.getTick());
            if (retained != null)
            {
                int[] channels = new int[this.cache.getChannelCount()];
                java.util.Arrays.fill(channels, -1);
                this.channelKeys.forEach((key, channel) -> channels[channel] = retained.keys().getOrDefault(key, -1));
                this.cache.restore(retained.cache(), channels);
                this.calculationComplete = retained.complete() && this.cache.getComputed() == retained.cache().getComputed();
                this.full = retained.full();
                this.lostAt = retained.lostAt();
                this.stale = true;
            }
            else if (handover != null)
            {
                this.adopt(handover);
            }
            else if (!this.manualCalculation())
            {
                this.stored = this.storedCandidate();
            }

            built = true;
            this.built = true;
        }
        finally
        {
            if (handover != null && handover.ground != null && this.window != handover.ground)
            {
                handover.ground.release();
            }

            this.handover = null;

            if (!built)
            {
                this.close();
            }
        }
    }

    private void assemble(int cursor)
    {
        this.cast.borrow();

        try
        {
            this.posed = 0;
            this.cast.apply(0);
            this.pickOrigin();

            this.world = new PhysicsWorld(SceneBuilder.debris(this.cast));
            this.timeline = new PhysicsTimeline(this.world);
            this.takeWorldSettings();

            SceneBuilder builder = new SceneBuilder(this, this.world);

            this.window = builder.buildGround(this.cast, this.handover == null ? null : this.handover.ground);
            this.actors.addAll(builder.buildActors(this.cast));
            this.reach();

            this.proxies = new EntityProxies(this.world);

            this.world.optimize();

            this.cache.seal();

            this.clips.prepareDeaths(this.cast, 0);

            for (SceneActor actor : this.actors)
            {
                actor.readCache(this.cache, -1, true);
            }

            for (SceneActor actor : this.actors)
            {
                actor.drive(this, true);
            }

            this.timeline.start();
            this.clips.apply(this.cast, 0);
            this.record(0);

            this.initial = this.standing(0);
        }
        finally
        {
            this.cast.restore(cursor);
        }
    }

    private SceneCheckpoints.Checkpoint standing(int tick)
    {
        RigMemory memory = new RigMemory();

        for (SceneActor actor : this.actors)
        {
            actor.remember(memory);
        }

        return new SceneCheckpoints.Checkpoint(tick, this.world.saveState(), memory.trim(), this.lostAt);
    }

    private void pickOrigin()
    {
        if (this.retained != null)
        {
            this.originX = this.retained.x();
            this.originY = this.retained.y();
            this.originZ = this.retained.z();
            return;
        }

        if (this.handover != null)
        {
            this.originX = this.handover.originX;
            this.originY = this.handover.originY;
            this.originZ = this.handover.originZ;
            return;
        }
        IEntity first = this.cast.first();

        if (first != null)
        {
            this.originX = Math.floor(first.getX());
            this.originY = Math.floor(first.getY());
            this.originZ = Math.floor(first.getZ());
        }
    }

    IEntity building;

    public void addDebugBody(SceneBody body)
    {
        if (body.owner == null)
        {
            body.owner = this.building;
        }

        body.setChannel(this.cache.addChannel());

        this.bodies.add(body);
    }

    List<Integer> groundBodies()
    {
        return this.groundBodies;
    }

    void addFloor(SceneBody floor)
    {
        this.bodies.add(floor);
    }

    void await(ModelForm form)
    {
        this.awaited.add(form);
    }

    public int addChannel()
    {
        return this.cache.addChannel();
    }

    public int addChannel(int floats)
    {
        return this.cache.addChannel(floats);
    }

    public PhysicsWorld getWorld()
    {
        return this.world;
    }

    public PhysicsCache getCache()
    {
        return this.cache;
    }

    public RagdollRig.Impact getDeathImpact(mchorse.bbs_mod.physics.actions.DeathActionClip clip)
    {
        return this.clips.deathImpact(clip, this.filmTick);
    }

    public List<SceneBody> getBodies()
    {
        return this.bodies;
    }

    List<SceneActor> getActors()
    {
        return this.actors;
    }

    public ActiveSceneState getActiveState()
    {
        return this.activeState;
    }

    public Film getFilm()
    {
        return this.film;
    }

    public int getFilmTick()
    {
        return this.filmTick;
    }

    public int getWorldBoxes()
    {
        return this.window == null ? 0 : this.window.boxes();
    }

    long stepIndex()
    {
        return this.step;
    }

    int posedTick()
    {
        return this.posed;
    }

    private void reach()
    {
        this.reach = SceneReach.of(this.cast, this.actors);
        this.cast.reach(this.reach);

        for (SceneActor actor : this.actors)
        {
            SceneCast.Member member = this.cast.find(actor.getEntity());

            actor.plan(member == null || SceneReach.anchored(member),
                member == null ? null : this.poses.actor(member.replay, actor.getEntity().getForm(), !this.posesChecked));
        }

        this.posesChecked = true;

        this.changes.follow(this.film, this.reach);
    }

    public void edited(Film film, List<BaseValue> values, boolean impulseEdit)
    {
        int first = SceneChanges.NONE;

        for (BaseValue value : values)
        {
            SceneChanges.Change change = this.changes.affected(film, value, this.reach);

            first = Math.min(first, change.tick());
            this.poses.edited(change);
        }

        if (first != SceneChanges.NONE)
        {
            this.invalidateFrom(first, impulseEdit);
        }
    }

    public float getGravity()
    {
        return this.gravity;
    }

    public boolean fieldReleases(double x, double y, double z)
    {
        return this.clips.releases(x, y, z);
    }

    public double getOriginX()
    {
        return this.originX;
    }

    public double getOriginY()
    {
        return this.originY;
    }

    public double getOriginZ()
    {
        return this.originZ;
    }

    public SceneStatus getStatus()
    {
        int ghosts = 0;
        int outside = 0;
        int lost = 0;

        for (SceneBody body : this.bodies)
        {
            if (body.isLost())
            {
                lost += 1;
            }
        }

        for (SceneActor actor : this.actors)
        {
            for (SceneRig rig : actor.getRigs())
            {
                if (rig.isGhost())
                {
                    ghosts += 1;
                }

                if (rig.isLost())
                {
                    lost += 1;
                }
                else if (rig.getScenePosition(this.probe) && this.isOutside(this.probe))
                {
                    outside += 1;
                }
            }
        }

        return new SceneStatus(
            this.filmTick,
            this.cache.getComputed() - 1,
            this.manualCalculation() && this.calculationComplete ? this.cache.getComputed() - 1 : this.recordingEnd(this.filmTick),
            this.cache.has(this.filmTick),
            this.manualCalculation() ? this.waitingForCalculation() : this.isStale() || !this.backgroundAllowed(),
            this.full,
            this.lostAt,
            this.world.getBodyCount(),
            ghosts,
            outside,
            lost);
    }

    private boolean anythingLost()
    {
        for (SceneBody body : this.bodies)
        {
            if (body.isLost())
            {
                return true;
            }
        }

        for (SceneActor actor : this.actors)
        {
            for (SceneRig rig : actor.getRigs())
            {
                if (rig.isLost())
                {
                    return true;
                }
            }
        }

        return false;
    }

    private boolean isOutside(Vector3f point)
    {
        return this.window != null && this.window.boxes() > 0 && !this.window.contains(point.x, point.y, point.z);
    }

    public void tick(int tick, boolean paced, boolean exporting)
    {
        if (tick < 0)
        {
            tick = 0;
        }

        this.filmTick = tick;

        this.land();

        this.applyWorldSettings();

        boolean advanced = tick == this.lastTicked + 1;
        boolean jumped = tick != this.lastTicked && !advanced;

        this.lastTicked = tick;

        if (this.proxies != null)
        {
            int from = this.proxies.liveTick(this, tick, advanced, jumped || exporting);

            if (from >= 0)
            {
                this.invalidateFrom(Math.max(1, from), false);
            }
        }

        if (this.manualCalculation() && !this.calculationRequested)
        {
            this.distribute(tick);
            return;
        }

        this.catchUpWithEdits();

        if (exporting)
        {
            this.recordUntil(tick, Long.MAX_VALUE);
        }
        else if (!paced)
        {
            this.compute(tick);
        }

        this.settle();
        this.distribute(tick);
    }

    public enum Demand
    {
        NONE, BACKGROUND, CATCH_UP, REQUESTED
    }

    public Demand demand()
    {
        boolean manual = this.manualCalculation();

        if (this.isStale() || this.full || (manual && !this.calculationRequested))
        {
            return Demand.NONE;
        }

        if (this.cache.getComputed() > (manual ? this.requestedEnd : this.recordingEnd(this.filmTick)))
        {
            return Demand.NONE;
        }

        if (manual)
        {
            return Demand.REQUESTED;
        }

        if (!this.cache.has(this.filmTick))
        {
            return Demand.CATCH_UP;
        }

        if (this.heavy && this.editor)
        {
            return Demand.NONE;
        }

        return this.backgroundAllowed() ? Demand.BACKGROUND : Demand.NONE;
    }

    public void updateLoad(boolean lowFps, long now)
    {
        int missing = this.cache.has(this.filmTick) ? 0 : Math.max(0, this.filmTick - this.cache.getComputed() + 1);
        boolean condition = lowFps || this.stepCost > HEAVY_STEP || (long) missing * this.stepCost > HEAVY_WAIT
            || this.activeState.getUsed() > ActiveSceneState.FULL_RATE * 2;

        if (condition)
        {
            this.lightSince = 0L;

            if (this.heavySince == 0L)
            {
                this.heavySince = now;
            }

            if (!this.heavy && now - this.heavySince >= HEAVY_AFTER)
            {
                this.heavy = true;
            }
        }
        else
        {
            this.heavySince = 0L;

            if (this.lightSince == 0L)
            {
                this.lightSince = now;
            }

            if (this.heavy && now - this.lightSince >= LIGHT_AFTER)
            {
                this.heavy = false;
            }
        }
    }

    public boolean isHeavy()
    {
        return this.heavy;
    }

    public boolean isEditor()
    {
        return this.editor;
    }

    public boolean isEditing()
    {
        return !this.backgroundAllowed();
    }

    public void advance(long deadline)
    {
        Demand demand = this.demand();

        if (demand == Demand.NONE)
        {
            this.land();

            return;
        }

        int end = this.manualCalculation() ? this.requestedEnd : this.recordingEnd(this.filmTick);

        if (demand == Demand.CATCH_UP)
        {
            end = Math.min(end, this.filmTick);
        }

        this.recordUntil(end, deadline);
        this.settle();
        this.redisplay();
    }

    public void recordCursor()
    {
        this.land();

        if (this.isStale() || (this.manualCalculation() && !this.calculationRequested) || this.cache.has(this.filmTick))
        {
            return;
        }

        this.recordUntil(this.filmTick, Long.MAX_VALUE);
        this.settle();
        this.redisplay();
    }

    private void settle()
    {
        this.calculationComplete = this.cache.getComputed()
            > (this.manualCalculation() ? this.requestedEnd : this.recordingEnd(this.filmTick));

        if (this.calculationRequested && (this.full || this.cache.getComputed() > this.requestedEnd))
        {
            this.calculationRequested = false;
        }
    }

    private void takeWorldSettings()
    {
        FilmPhysics physics = FilmPhysics.of(this.film);

        this.gravity = physics.gravity.get();
        this.speed = physics.speed.get();
        this.collisionSteps = physics.collisionSteps.get();

        this.world.setGravity(this.gravity);
        this.world.setSpeed(this.speed);
        this.world.setCollisionSteps(this.collisionSteps);
    }

    private void applyWorldSettings()
    {
        FilmPhysics physics = FilmPhysics.of(this.film);
        float gravity = physics.gravity.get();
        int steps = physics.collisionSteps.get();
        float speed = physics.speed.get();

        if (gravity == this.gravity && steps == this.collisionSteps && speed == this.speed)
        {
            return;
        }

        this.gravity = gravity;
        this.speed = speed;
        this.collisionSteps = steps;

        this.world.setGravity(gravity);
        this.world.setSpeed(speed);
        this.world.setCollisionSteps(steps);

        this.invalidate();
    }

    private void compute(int cursor)
    {
        int end = this.manualCalculation() ? this.requestedEnd : this.recordingEnd(cursor);

        if (this.cache.getComputed() > end)
        {
            return;
        }

        boolean catchup = !this.cache.has(cursor);

        if (!catchup && !this.backgroundAllowed())
        {
            return;
        }

        this.recordUntil(end, System.nanoTime() + (catchup ? CATCHUP_BUDGET : LOOKAHEAD_BUDGET));
    }

    private void recordUntil(int end, long deadline)
    {
        if (!this.launched && (this.cache.getComputed() > end || !this.mayStep(deadline) && !this.mayLaunch(deadline)))
        {
            return;
        }

        this.cast.borrow();

        try
        {
            this.landBorrowed();

            while (this.cache.getComputed() <= end)
            {
                if (!this.cache.canWrite(this.timeline.getTick() + 1))
                {
                    if (!this.full)
                    {
                        this.full = true;

                        BBSPhysics.LOGGER.warn("The physics recording is full at tick {}; later frames of this film show animation only.", this.cache.getComputed());
                    }

                    break;
                }

                if (!this.mayStep(deadline))
                {
                    if (this.mayLaunch(deadline))
                    {
                        this.launch();
                    }

                    break;
                }

                long started = System.nanoTime();

                this.step();

                this.steppedAt = System.nanoTime();

                long cost = this.steppedAt - started;

                this.stepCost = this.stepCost == 0 ? cost : (this.stepCost * 7 + cost) / 8;
            }
        }
        finally
        {
            this.cast.restore(this.filmTick);
        }
    }

    private boolean mayStep(long deadline)
    {
        if (deadline == Long.MAX_VALUE)
        {
            return true;
        }

        long now = System.nanoTime();

        return now - this.steppedAt >= MIN_PROGRESS || deadline - now >= this.stepCost;
    }

    private void step()
    {
        this.complete(this.timeline.step(this::poseTick));
    }

    private void complete(int tick)
    {
        this.record(tick);
        this.staging = null;

        if (!this.verifying && this.checkpoints.due(tick))
        {
            this.checkpoint(tick);
        }

        if (this.stored != null && !this.verifying && tick >= STORED_CHECK)
        {
            this.takeStored();
        }
    }

    private boolean mayLaunch(long deadline)
    {
        return deadline != Long.MAX_VALUE && !this.verifying && PhysicsThreads.backgroundAllowed()
            && this.world.getStepCost() >= LAUNCH_ABOVE && deadline - System.nanoTime() >= this.launchCost;
    }

    private void launch()
    {
        long started = System.nanoTime();

        this.timeline.begin(this::poseTick);
        this.launched = true;

        long cost = System.nanoTime() - started;

        this.launchCost = this.launchCost == 0 ? cost : (this.launchCost * 7 + cost) / 8;

        if (!this.launchNoted)
        {
            this.launchNoted = true;

            BBSPhysics.LOGGER.info("Physics scene for film \"{}\" is heavy, {} ms of solver a step: its steps finish beside the frames being drawn.",
                this.film == null ? "?" : this.film.getId(), String.format(java.util.Locale.ROOT, "%.1f", this.world.getStepCost()));
        }
    }

    public void land()
    {
        if (!this.launched)
        {
            return;
        }

        this.cast.borrow();

        try
        {
            this.landBorrowed();
        }
        finally
        {
            this.cast.restore(this.filmTick);
        }

        this.settle();
        this.redisplay();
    }

    private void landBorrowed()
    {
        if (!this.launched)
        {
            return;
        }

        this.launched = false;

        int tick = this.timeline.finish();

        this.cast.applyReached(tick);
        this.clips.prepareDeaths(this.cast, tick);

        for (SceneActor actor : this.actors)
        {
            actor.readCache(this.cache, tick - 1, true);
        }

        this.anchorsFirst((actor) -> actor.republish(this.staging, tick));
        this.complete(tick);

        this.steppedAt = System.nanoTime();
    }

    private void poseTick(int tick)
    {
        this.step += 1;
        this.posed = tick;
        this.activeState.begin(tick);
        this.cast.applyReached(tick);
        this.clips.prepareDeaths(this.cast, tick);

        for (SceneActor actor : this.actors)
        {
            actor.readCache(this.cache, tick - 1, true);
        }

        this.staging = this.cache.beginFrame(tick);
        this.recordPoses(tick, this.staging, true);

        if (this.proxies != null)
        {
            this.proxies.pose(this, this.world.getBodies(), tick, this.world.getDeltaTime());
        }

        this.wakeAround(tick);

        this.clips.collectFields(this.cast, tick);

        for (SceneActor actor : this.actors)
        {
            actor.drive(this, false);
        }

        this.clips.apply(this.cast, tick);

        if (this.proxies != null)
        {
            this.proxies.push(this, tick);
        }
    }

    private void record(int tick)
    {
        PhysicsCache pending = this.cache.beginFrame(tick);

        for (SceneBody body : this.bodies)
        {
            body.record(this.world.getBodies(), this.cache, tick);
        }

        this.recordPoses(tick, pending, false);
        this.cache.commit(tick);

        if (this.lostAt < 0 && this.anythingLost())
        {
            this.lostAt = tick;
        }
    }

    private void recordPoses(int tick, PhysicsCache pending, boolean staging)
    {
        this.anchorsFirst((actor) -> actor.record(this.world, this, this.cache, pending, tick, staging));
    }

    private void anchorsFirst(Consumer<SceneActor> visit)
    {
        Set<IEntity> visited = Collections.newSetFromMap(new IdentityHashMap<>());

        for (SceneActor actor : this.actors)
        {
            this.anchorsFirst(actor.getEntity(), visit, visited);
        }
    }

    private void anchorsFirst(IEntity entity, Consumer<SceneActor> visit, Set<IEntity> visited)
    {
        if (entity == null || !visited.add(entity))
        {
            return;
        }

        Anchor anchor = FilmMatrices.getAnchor(entity);

        if (anchor != null)
        {
            this.anchorsFirst(this.entities.get(anchor.replay), visit, visited);

            if (anchor.previous != null)
            {
                this.anchorsFirst(this.entities.get(anchor.previous.replay), visit, visited);
            }
        }

        SceneActor actor = this.actorOf(entity);

        if (actor != null)
        {
            visit.accept(actor);
        }
    }

    private void distribute(int tick)
    {
        if (this.showsImpulsePreview(tick))
        {
            this.showImpulsePreview();
            this.drawnTick = tick;
            this.teleport = true;
            this.shownJumped = true;
            this.shownPrevious = tick;
            return;
        }

        this.impulsePreview = null;

        boolean jumped = this.teleport || (tick != this.drawnTick && tick != this.drawnTick + 1);

        this.teleport = false;
        this.shownJumped = jumped;
        this.shownPrevious = jumped ? tick : this.drawnTick;

        for (SceneBody body : this.bodies)
        {
            body.readCache(this.cache, tick, jumped);
        }

        for (SceneActor actor : this.actors)
        {
            if (!jumped)
            {
                actor.readCache(this.cache, this.drawnTick, true);
            }

            actor.readCache(this.cache, tick, jumped);
        }

        this.drawnTick = tick;
    }

    private void redisplay()
    {
        if (this.drawnTick < 0)
        {
            return;
        }

        if (this.showsImpulsePreview(this.drawnTick))
        {
            this.showImpulsePreview();
            return;
        }

        for (SceneBody body : this.bodies)
        {
            if (!this.shownJumped)
            {
                body.readCache(this.cache, this.shownPrevious, true);
            }

            body.readCache(this.cache, this.drawnTick, this.shownJumped);
        }

        for (SceneActor actor : this.actors)
        {
            if (!this.shownJumped)
            {
                actor.readCache(this.cache, this.shownPrevious, true);
            }

            actor.readCache(this.cache, this.drawnTick, this.shownJumped);
        }
    }

    private boolean showsImpulsePreview(int tick)
    {
        return this.impulsePreview != null && tick == this.impulsePreviewTick
            && !this.cache.has(tick) && !this.full && this.lostAt < 0;
    }

    private void showImpulsePreview()
    {
        for (SceneBody body : this.bodies) body.readCache(this.impulsePreview, 0, true);
        for (SceneActor actor : this.actors) actor.readCache(this.impulsePreview, 0, true);
    }

    private int recordingEnd(int cursor)
    {
        if (this.proxies != null && this.proxies.isLive())
        {
            return cursor;
        }

        int duration = this.film == null ? 0 : this.film.camera.calculateDuration();

        return Math.max(cursor, duration + LOOKAHEAD_PAST_END);
    }

    public void worldEdited(net.minecraft.world.World world, List<net.minecraft.util.math.BlockPos> changed, int generation)
    {
        if (world == null || this.world == null || this.window == null || this.window.sections().isEmpty() || changed.isEmpty())
        {
            return;
        }

        this.land();

        java.util.TreeSet<Integer> touched = new java.util.TreeSet<>();

        for (net.minecraft.util.math.BlockPos pos : changed)
        {
            for (net.minecraft.util.math.Direction direction : net.minecraft.util.math.Direction.values())
            {
                this.touch(touched, pos.getX() + direction.getOffsetX(), pos.getY() + direction.getOffsetY(), pos.getZ() + direction.getOffsetZ());
            }

            this.touch(touched, pos.getX(), pos.getY(), pos.getZ());
        }

        if (touched.isEmpty())
        {
            return;
        }

        com.github.stephengold.joltjni.BodyInterface bodies = this.world.getBodies();

        for (int index : touched)
        {
            com.github.stephengold.joltjni.readonly.ConstShape shape = this.window.shapeFor(world, index, generation);

            if (shape != null && index < this.groundBodies.size())
            {
                bodies.setShape(this.groundBodies.get(index), shape, false, com.github.stephengold.joltjni.enumerate.EActivation.DontActivate);
            }
        }

        int tick = Math.max(1, this.filmTick);

        for (net.minecraft.util.math.BlockPos pos : changed)
        {
            this.wakes.add(new double[] {tick, pos.getX() + 0.5D - this.originX, pos.getY() + 0.5D - this.originY, pos.getZ() + 0.5D - this.originZ});
        }

        this.invalidateFrom(tick, false);
    }

    private void touch(java.util.Set<Integer> touched, int x, int y, int z)
    {
        if (this.window.collects(x, y, z))
        {
            int index = this.window.sectionOf(x, y, z);

            if (index >= 0)
            {
                touched.add(index);
            }
        }
    }

    private void wakeAround(int tick)
    {
        if (this.wakes.isEmpty())
        {
            return;
        }

        if (anyBroadPhase == null)
        {
            anyBroadPhase = new com.github.stephengold.joltjni.BroadPhaseLayerFilter();
            anyObject = new com.github.stephengold.joltjni.ObjectLayerFilter();
        }

        for (double[] wake : this.wakes)
        {
            if ((int) wake[0] != tick)
            {
                continue;
            }

            try (com.github.stephengold.joltjni.AaBox box = new com.github.stephengold.joltjni.AaBox(new com.github.stephengold.joltjni.Vec3((float) wake[1], (float) wake[2], (float) wake[3]), 3F))
            {
                this.world.getBodies().activateBodiesInAaBox(box, anyBroadPhase, anyObject);
            }
        }
    }

    private boolean manualCalculation()
    {
        return this.editor && BBSPhysicsSettings.manualCalculation != null && BBSPhysicsSettings.manualCalculation.get();
    }

    public boolean waitingForCalculation()
    {
        return this.manualCalculation() && !this.calculationComplete && !this.calculationRequested && !this.full
            && (this.isStale() || this.cache.getComputed() <= this.recordingEnd(this.filmTick));
    }

    public void requestCalculation(int tick)
    {
        this.land();
        this.filmTick = Math.max(0, tick);
        this.applyWorldSettings();
        this.invalidate();
        this.calculationComplete = false;
        this.requestedEnd = this.recordingEnd(this.filmTick);
        this.calculationRequested = true;
    }

    private boolean backgroundAllowed()
    {
        return System.nanoTime() - this.editedAt >= IDLE_AFTER_EDIT;
    }

    public void invalidate()
    {
        this.invalidate(false);
    }

    public void invalidate(boolean impulseEdit)
    {
        this.invalidateFrom(0, impulseEdit);
    }

    public void invalidateFrom(int tick, boolean impulseEdit)
    {
        this.stored = null;

        if (this.manualCalculation())
        {
            this.stale = true;
            this.calculationRequested = false;
            return;
        }

        if (tick <= 0)
        {
            this.clips.clearDeathImpacts();
        }

        if (!impulseEdit)
        {
            this.impulsePreview = null;
        }
        else if (this.filmTick >= this.takenBackFrom(tick) && !this.isStale() && this.drawnTick == this.filmTick && this.cache.has(this.filmTick))
        {
            this.impulsePreview = this.cache.copyFrame(this.filmTick);
            this.impulsePreviewTick = this.filmTick;
        }

        if (tick <= 0)
        {
            this.stale = true;
        }
        else
        {
            this.staleFrom = Math.min(this.staleFrom, tick);
        }

        this.calculationRequested = false;
        this.calculationComplete = false;
        this.editedAt = System.nanoTime();
    }

    private int takenBackFrom(int tick)
    {
        if (tick <= 0)
        {
            return 0;
        }

        if (tick >= this.cache.getComputed())
        {
            return FRESH;
        }

        SceneCheckpoints.Checkpoint checkpoint = this.checkpoints.before(tick);

        return checkpoint == null ? 0 : checkpoint.tick() + 1;
    }

    private boolean isStale()
    {
        return this.stale || this.staleFrom != FRESH;
    }

    private void catchUpWithEdits()
    {
        if (this.stale)
        {
            this.stale = false;
            this.staleFrom = FRESH;

            this.rewind();
        }
        else if (this.staleFrom != FRESH)
        {
            int from = this.staleFrom;

            this.staleFrom = FRESH;

            this.resume(from);
        }
    }

    private void resume(int from)
    {
        if (from < this.cache.getComputed())
        {
            SceneCheckpoints.Checkpoint checkpoint = this.checkpoints.before(from);

            if (checkpoint == null || !this.restore(checkpoint))
            {
                this.rewind();

                return;
            }
        }

        this.reach();
    }

    private boolean restore(SceneCheckpoints.Checkpoint checkpoint)
    {
        if (!this.putBack(checkpoint))
        {
            return false;
        }

        int tick = checkpoint.tick();

        this.cache.truncate(tick + 1);
        this.checkpoints.dropAfter(tick);
        this.clips.dropDeathImpactsAfter(tick);
        this.full = false;

        this.teleport = true;

        return true;
    }

    private boolean putBack(SceneCheckpoints.Checkpoint checkpoint)
    {
        RigMemory memory = checkpoint.rigs().rewind();

        try
        {
            for (SceneActor actor : this.actors)
            {
                actor.recall(memory, this.world);
            }

            if (!memory.isDrained())
            {
                throw new IllegalStateException("A checkpoint was not read back to its end");
            }
        }
        catch (RuntimeException e)
        {
            BBSPhysics.LOGGER.error("A physics checkpoint could not be read back; the recording starts over instead.", e);

            return false;
        }

        if (!this.world.restoreState(checkpoint.world()))
        {
            BBSPhysics.LOGGER.warn("Jolt refused a physics checkpoint at tick {}; the recording starts over instead.", checkpoint.tick());

            return false;
        }

        this.timeline.resume(checkpoint.tick());
        this.lostAt = checkpoint.lostAt();

        this.step += 1;

        return true;
    }

    SceneHandover handOver()
    {
        this.land();

        int tick = this.timeline.getTick();
        boolean standing = !this.stale && !this.verifying && this.cache.getComputed() == tick + 1;

        if (standing)
        {
            this.checkpoints.add(this.standing(tick));
        }

        SceneHandover handover = new SceneHandover(this.film, this.originX, this.originY, this.originZ, this.window,
            this.cache, Map.copyOf(this.channelKeys), this.world.getBodyCount(), this.checkpoints, tick,
            this.changes, this.reach, this.clips.deathImpacts(), this.full, !standing, this.staleFrom,
            this.gravity, this.speed, this.collisionSteps);

        this.groundHandedOver = true;

        return handover;
    }

    private void adopt(SceneHandover given)
    {
        SceneCheckpoints.Checkpoint standing = given.stale ? null : given.checkpoints.at(given.tick);

        boolean sameGround = this.window != null && given.ground != null && this.window == given.ground;

        boolean sameKnobs = given.gravity == this.gravity && given.speed == this.speed && given.collisionSteps == this.collisionSteps;

        if (standing == null || !sameGround || !sameKnobs || !given.channels.equals(this.channelKeys)
            || !given.cache.sameLayout(this.cache) || given.bodies != this.world.getBodyCount())
        {
            return;
        }

        PhysicsCache built = this.cache;
        SceneCheckpoints none = this.checkpoints;

        this.cache = given.cache;
        this.checkpoints = given.checkpoints;

        if (!this.putBack(standing))
        {
            this.cache = built;
            this.checkpoints = none;
            this.stale = true;

            return;
        }

        this.clips.adoptDeathImpacts(given.impacts);
        this.full = given.full;
        this.staleFrom = given.staleFrom;

        this.teleport = true;

        BBSPhysics.LOGGER.info("Physics scene for film \"{}\" took over the recording of the one before it: {} ticks, standing on tick {}{}.",
            this.film == null ? "?" : this.film.getId(), this.cache.getComputed(), given.tick,
            this.staleFrom == FRESH ? "" : ", recording again from tick " + this.staleFrom);
    }

    private RecordingStore.Stored storedCandidate()
    {
        if (this.film == null || this.film.getId() == null)
        {
            return null;
        }

        try
        {
            RecordingStore.Stored stored = RecordingStore.load(this.film.getId(), this.worldKey);

            if (stored == null)
            {
                return null;
            }

            String why = this.unlike(stored);

            if (why != null)
            {
                BBSPhysics.LOGGER.info("The physics recording kept on disk for film \"{}\" is not used: {}. The film is recorded afresh.", this.film.getId(), why);

                return null;
            }

            return stored;
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.warn("The physics recording kept on disk could not be checked; the film is recorded afresh.", e);

            return null;
        }
    }

    private String unlike(RecordingStore.Stored stored)
    {
        if (!RecordingStore.same(stored.environment(), RecordingStore.environment()))
        {
            return "the addon, BBS or the game is another build";
        }

        if (stored.ticks() <= STORED_CHECK || stored.floats().length != stored.ticks() * this.cache.getStride())
        {
            return "it is too short to check";
        }

        if (stored.originX() != this.originX || stored.originY() != this.originY || stored.originZ() != this.originZ
            || stored.gravity() != this.gravity || stored.speed() != this.speed || stored.collisionSteps() != this.collisionSteps)
        {
            return "the film's physics knobs or its first actor's place differ";
        }

        if (this.window == null || !RecordingStore.same(stored.ground(), this.window.ground()))
        {
            return "the blocks of the world under the film differ";
        }

        if (stored.bodies() != this.world.getBodyCount() || !stored.channels().equals(this.channelKeys) || !this.sameWidths(stored.widths()))
        {
            return "the film builds into other bodies";
        }

        boolean standing = false;

        for (SceneCheckpoints.Checkpoint checkpoint : stored.checkpoints())
        {
            standing |= checkpoint.tick() == stored.standing();
        }

        if (!standing || stored.standing() != stored.ticks() - 1)
        {
            return "it ends without a checkpoint to go on from";
        }

        if (!RecordingStore.same(stored.assets(), RecordingStore.assets(this.actorForms())))
        {
            return "a model or picture file of the film's forms changed";
        }

        if (!RecordingStore.same(stored.filmData(), this.filmFingerprint()))
        {
            return "the film says something else now";
        }

        return null;
    }

    private boolean sameWidths(int[] widths)
    {
        if (widths.length != this.cache.getChannelCount())
        {
            return false;
        }

        for (int i = 0; i < widths.length; i++)
        {
            if (widths[i] != this.cache.getWidth(i))
            {
                return false;
            }
        }

        return true;
    }

    private List<Form> actorForms()
    {
        List<Form> forms = new ArrayList<>(this.actors.size());

        for (SceneActor actor : this.actors)
        {
            Form form = actor.getEntity().getForm();

            if (form != null)
            {
                forms.add(form);
            }
        }

        return forms;
    }

    private byte[] filmFingerprint()
    {
        Fingerprint print = new Fingerprint();

        this.changes.fingerprint(this.film, this.reach, print);

        return print.digest();
    }

    private void takeStored()
    {
        RecordingStore.Stored stored = this.stored;

        this.stored = null;

        PhysicsCache kept = this.cache.withRecorded(stored.floats(), stored.ticks());

        for (int tick = 0; tick <= STORED_CHECK; tick++)
        {
            int channel = this.cache.firstDifference(kept, tick);

            if (channel >= 0)
            {
                BBSPhysics.LOGGER.info("The physics recording kept on disk for film \"{}\" is not used: recorded afresh, tick {} differs, first on channel '{}'. The film is recorded afresh.",
                    this.film.getId(), tick, this.channelName(channel));

                return;
            }
        }

        SceneCheckpoints checkpoints = new SceneCheckpoints();
        SceneCheckpoints.Checkpoint standing = null;

        for (SceneCheckpoints.Checkpoint checkpoint : stored.checkpoints())
        {
            checkpoints.add(checkpoint);

            if (checkpoint.tick() == stored.standing())
            {
                standing = checkpoint;
            }
        }

        PhysicsCache fresh = this.cache;
        SceneCheckpoints own = this.checkpoints;

        this.cache = kept;
        this.checkpoints = checkpoints;

        if (standing == null || !this.putBack(standing))
        {
            this.cache = fresh;
            this.checkpoints = own;
            this.stale = true;

            return;
        }

        this.full = stored.full();
        this.teleport = true;

        BBSPhysics.LOGGER.info("Physics scene for film \"{}\" took the recording kept on disk: {} ticks.", this.film.getId(), this.cache.getComputed());
    }

    private RecordingStore.Stored storable()
    {
        if (this.manualCalculation() || this.film == null || this.film.getId() == null || this.stale || this.staleFrom != FRESH
            || this.verifying || this.window == null)
        {
            return null;
        }

        int tick = this.timeline.getTick();

        if (this.cache.getComputed() != tick + 1 || tick <= STORED_CHECK)
        {
            return null;
        }

        try
        {
            this.checkpoints.add(this.standing(tick));

            int[] widths = new int[this.cache.getChannelCount()];

            for (int i = 0; i < widths.length; i++)
            {
                widths[i] = this.cache.getWidth(i);
            }

            return new RecordingStore.Stored(this.film.getId(), this.worldKey, RecordingStore.environment(),
                RecordingStore.assets(this.actorForms()), this.filmFingerprint(), this.window.ground(),
                this.originX, this.originY, this.originZ, this.gravity, this.speed, this.collisionSteps,
                this.world.getBodyCount(), new java.util.LinkedHashMap<>(this.channelKeys), widths, this.cache.getComputed(),
                this.cache.recorded(), this.full, this.checkpoints.all(), tick);
        }
        catch (Throwable e)
        {
            BBSPhysics.LOGGER.warn("A physics recording could not be put together to be kept on disk.", e);

            return null;
        }
    }

    private void checkpoint(int tick)
    {
        RigMemory memory = new RigMemory();

        for (SceneActor actor : this.actors)
        {
            actor.remember(memory);
        }

        this.checkpoints.add(new SceneCheckpoints.Checkpoint(tick, this.world.saveState(), memory.trim(), this.lostAt));

        if (CHECK_RESUME)
        {
            this.verify(tick);
        }
    }

    private void verify(int tick)
    {
        SceneCheckpoints.Checkpoint earlier = this.checkpoints.before(tick);
        SceneCheckpoints.Checkpoint latest = this.checkpoints.at(tick);

        if (earlier == null || latest == null || this.verifyReported)
        {
            return;
        }

        PhysicsCache straight = this.cache;

        this.verifying = true;

        try
        {
            this.cache = straight.copyPrefix(earlier.tick() + 1);

            if (!this.putBack(earlier))
            {
                return;
            }

            for (int at = earlier.tick() + 1; at <= tick; at++)
            {
                this.step();

                int channel = straight.firstDifference(this.cache, at);

                if (channel >= 0)
                {
                    this.verifyReported = true;

                    BBSPhysics.LOGGER.warn("Physics checkpoint check: picked up at tick {}, the recording differs from the run that made it at tick {}, first on channel '{}'. Something a rig carries between ticks is not in its checkpoint.",
                        earlier.tick(), at, this.channelName(channel));

                    break;
                }
            }
        }
        finally
        {
            this.cache = straight;
            this.putBack(latest);
            this.verifying = false;
        }
    }

    private String channelName(int channel)
    {
        for (Map.Entry<String, Integer> entry : this.channelKeys.entrySet())
        {
            if (entry.getValue() == channel)
            {
                return entry.getKey();
            }
        }

        return "#" + channel;
    }

    public PhysicsBake.Result bake(Replay replay, String formPath)
    {
        return this.bake(replay, formPath, Integer.MAX_VALUE);
    }

    public PhysicsBake.Result bake(Replay replay, String formPath, int until)
    {
        this.land();

        SceneCast.Member member = this.cast.find(replay);
        SceneActor actor = member == null ? null : this.actorOf(member.entity);

        if (actor == null)
        {
            return null;
        }

        int end = Math.min(until, this.film == null ? 0 : this.film.camera.calculateDuration());
        int last = Math.min(end, this.ensureRecorded(end));
        PhysicsBake bake = new PhysicsBake(this.film, replay, formPath);

        this.cast.borrow();

        try
        {
            for (int tick = 0; tick <= last; tick++)
            {
                this.cast.apply(tick);
                this.clips.prepareDeaths(this.cast, tick);

                Form root = member.entity.getForm();

                if (root == null)
                {
                    continue;
                }

                try
                {
                    evaluatePose(member.entity, root);
                }
                catch (Throwable e)
                {
                    continue;
                }

                bake.at(tick);

                if (formPath == null || formPath.isEmpty()) bake.anchorFrame(root, new Matrix4f());

                Anchor anchor = FilmMatrices.getAnchor(member.entity);
                if ((formPath == null || formPath.isEmpty()) && SceneActor.releaseAnchor(anchor) != anchor)
                {
                    for (SceneActor other : this.actors) other.readCache(this.cache, tick, true);
                    Matrix4f effective = this.actorWorld(member.entity);
                    Anchor authored = anchor.copy();
                    authored.previous = anchor.previous == null ? null : anchor.previous.copy();
                    authored.x = anchor.x;
                    Matrix4f plain = FilmMatrices.getMatrixForRenderWithRotation(member.entity, 0D, 0D, 0D, 1F);
                    Pair<Matrix4f, Float> resolved = FilmMatrices.getTotalMatrix(
                        this.entities, authored, plain, 0D, 0D, 0D, 1F, 0, false, null);
                    bake.anchorFrame(root, new Matrix4f(resolved.a == null ? plain : resolved.a).invert().mul(effective));
                }

                for (SceneRig rig : actor.getRigs())
                {
                    rig.bake(this.cache, tick, bake);
                }

                bake.finishTick();
            }
        }
        finally
        {
            this.cast.restore(this.filmTick);

            this.teleport = true;
            this.distribute(this.filmTick);
        }

        return bake.write();
    }

    public PhysicsBake.Result bake(Replay replay)
    {
        return this.bake(replay, null);
    }

    private int ensureRecorded(int end)
    {
        this.applyWorldSettings();
        this.catchUpWithEdits();
        this.recordUntil(end, Long.MAX_VALUE);

        return this.cache.getComputed() - 1;
    }

    private SceneActor actorOf(IEntity entity)
    {
        for (SceneActor actor : this.actors)
        {
            if (actor.getEntity() == entity)
            {
                return actor;
            }
        }

        return null;
    }

    private void rewind()
    {
        this.clips.clearDeathImpacts();
        this.cast.borrow();

        try
        {
            this.step += 1;
            this.posed = 0;
            this.reach();
            this.checkpoints.clear();

            if (this.initial != null && this.putBack(this.initial))
            {
                this.world.setGravity(this.gravity);
                this.world.setSpeed(this.speed);
                this.world.setCollisionSteps(this.collisionSteps);
            }

            this.cast.apply(0);
            this.clips.prepareDeaths(this.cast, 0);

            for (SceneActor actor : this.actors)
            {
                actor.readCache(this.cache, -1, true);
            }

            for (SceneActor actor : this.actors)
            {
                actor.drive(this, true);
            }

            this.timeline.start();
            this.cache.clear();
            this.full = false;
            this.lostAt = -1;

            this.clips.apply(this.cast, 0);
            this.record(0);
        }
        finally
        {
            this.cast.restore(this.filmTick);
        }

        this.teleport = true;
    }

    ChainRig.Attach resolveAttach(ChainForm form)
    {
        Anchor anchor = form.attach.get();

        if (anchor == null)
        {
            return ChainRig.Attach.NONE;
        }

        Anchor resolve;
        float weight;

        if (anchor.previous != null && anchor.isFadeIn())
        {
            resolve = anchor;
            weight = anchor.x;
        }
        else if (anchor.previous != null && anchor.isFadeOut())
        {
            resolve = anchor.previous;
            weight = 1F - anchor.x;
        }
        else
        {
            resolve = anchor;
            weight = 1F;
        }

        if (weight <= 0F || !resolve.hasTarget())
        {
            return ChainRig.Attach.NONE;
        }

        IEntity target = this.entities.get(resolve.replay);

        if (target == null)
        {
            return ChainRig.Attach.NONE;
        }

        for (SceneActor actor : this.actors)
        {
            if (actor.getEntity() != target)
            {
                continue;
            }

            for (SceneRig rig : actor.getRigs())
            {
                if (rig instanceof BodyRig body && body.getPath().isEmpty())
                {
                    return new ChainRig.Attach(ChainRig.ATTACH_BODY, weight, 0F, 0F, 0F, body.getBodyId());
                }
            }
        }

        Anchor targetAnchor = resolve;

        if (anchor.isFadeIn() || anchor.isFadeOut())
        {
            targetAnchor = resolve.copy();
            targetAnchor.previous = null;
            targetAnchor.x = 1F;
        }

        Pair<Matrix4f, Float> matrix = FilmMatrices.getTotalMatrix(
            this.entities, targetAnchor, new Matrix4f(), 0D, 0D, 0D, 1F, 0, true, null);

        if (matrix.a == null)
        {
            return ChainRig.Attach.NONE;
        }

        Vector3f position = matrix.a.getTranslation(new Vector3f());

        return new ChainRig.Attach(
            ChainRig.ATTACH_PIN,
            weight,
            (float) (position.x - this.originX),
            (float) (position.y - this.originY),
            (float) (position.z - this.originZ),
            -1);
    }

    Matrix4f actorWorld(IEntity entity)
    {
        return this.actorWorld(entity, 1F);
    }

    Matrix4f actorWorld(IEntity entity, float transition)
    {
        return this.actorWorld(entity, transition, true);
    }

    Matrix4f actorWorld(IEntity entity, float transition, boolean anchoredFrame)
    {
        Matrix4f matrix = FilmMatrices.getMatrixForRenderWithRotation(entity, 0D, 0D, 0D, transition);
        Form root = entity.getForm();

        if (root == null || !anchoredFrame)
        {
            return matrix;
        }

        Pair<Matrix4f, Float> anchored = FilmMatrices.getTotalMatrix(
            this.entities, FilmMatrices.getAnchor(entity), matrix, 0D, 0D, 0D, transition, 0, false, null);

        return anchored.a == null ? matrix : anchored.a;
    }

    static MatrixCache evaluatePose(IEntity entity, Form root)
    {
        ensureAnimators(root);

        boolean evaluating = RagdollPoseApplier.isEvaluating();
        RagdollPoseApplier.setEvaluating(true);

        try
        {
            return FormUtilsClient.getRenderer(root).collectMatrices(entity, 1F);
        }
        finally
        {
            RagdollPoseApplier.setEvaluating(evaluating);
        }
    }

    static void ensureAnimators(Form form)
    {
        FormTreeWalk.walk(form, (child, path, anchor) ->
        {
            if (FormUtilsClient.getRenderer(child) instanceof ModelFormRenderer model)
            {
                model.ensureAnimator(0F);
            }

            return true;
        });
    }

    public boolean needsRebuild()
    {
        if (this.manualCalculation()) return false;
        FilmPhysics physics = FilmPhysics.of(this.film);
        return this.window == null
            || this.window.radius() != physics.worldRadius.get()
            || this.window.below() != physics.worldBelow.get()
            || this.window.above() != physics.worldAbove.get()
            || this.modelArrived();
    }

    private boolean modelArrived()
    {
        for (ModelForm form : this.awaited)
        {
            if (ModelFormRenderer.getModel(form) != null)
            {
                return true;
            }
        }

        return false;
    }

    @Override
    public void close()
    {
        try
        {
            this.land();
        }
        catch (Throwable e)
        {
            this.launched = false;
            this.built = false;

            BBSPhysics.LOGGER.warn("A physics step left running beside the frames could not be brought in as the scene closed.", e);
        }

        if (this.built && !this.groundHandedOver)
        {
            RecordingStore.Stored keep = this.storable();

            if (keep != null)
            {
                RecordingStore.save(keep);
            }
        }

        this.built = false;

        for (SceneActor actor : this.actors)
        {
            actor.release();
        }

        this.bodies.clear();
        this.actors.clear();
        this.cast.clear();

        if (this.world != null)
        {
            this.world.close();
        }

        if (!this.groundHandedOver && this.window != null)
        {
            this.window.release();
        }
    }
}
