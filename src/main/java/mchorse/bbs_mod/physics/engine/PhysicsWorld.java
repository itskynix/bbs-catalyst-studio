package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.BodyInterface;
import com.github.stephengold.joltjni.BroadPhaseLayerInterfaceTable;
import com.github.stephengold.joltjni.JobSystem;
import com.github.stephengold.joltjni.JobSystemSingleThreaded;
import com.github.stephengold.joltjni.ObjectLayerPairFilterTable;
import com.github.stephengold.joltjni.ObjectVsBroadPhaseLayerFilterTable;
import com.github.stephengold.joltjni.PhysicsSystem;
import com.github.stephengold.joltjni.StateRecorderImpl;
import com.github.stephengold.joltjni.TempAllocator;
import com.github.stephengold.joltjni.TempAllocatorImplWithMallocFallback;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Future;

public class PhysicsWorld implements AutoCloseable
{
    public static final int COLLISION_STEPS = 3;

    public static final float EARTH_GRAVITY = 9.81F;

    public static final float TICK = 1F / 20F;

    private static final int MAX_BODIES = 4096;
    private static final int MAX_BODY_PAIRS = 4096;
    private static final int MAX_CONTACTS = 2048;

    private static final int CONTACTS_PER_DEBRIS = 16;

    private static final int TEMP_ALLOCATOR_BYTES = 8 * 1024 * 1024;
    static final int JOB_QUEUE = 2048;

    private final ObjectLayerPairFilterTable pairFilter;
    private final BroadPhaseLayerInterfaceTable broadPhaseLayers;
    private final ObjectVsBroadPhaseLayerFilterTable broadPhaseFilter;

    private final PhysicsSystem system;
    private final BodyInterface bodies;
    private final TempAllocator temp;
    private final JobSystem jobs;

    private final PhysicsThreads.Choice threads = new PhysicsThreads.Choice();

    private double cost;

    private Future<Long> running;

    private int runningBodies;

    private boolean teaches;
    private boolean runningTeaches;

    private boolean closed;

    private int collisionSteps = COLLISION_STEPS;
    private float speed = 1F;

    public PhysicsWorld()
    {
        this(0);
    }

    public PhysicsWorld(int debris)
    {
        this.pairFilter = PhysicsLayers.newPairFilter();
        this.broadPhaseLayers = PhysicsLayers.newBroadPhaseLayers();
        this.broadPhaseFilter = PhysicsLayers.newBroadPhaseFilter(this.broadPhaseLayers, this.pairFilter);

        this.system = new PhysicsSystem();
        this.system.init(MAX_BODIES + debris, 0, MAX_BODY_PAIRS + debris * CONTACTS_PER_DEBRIS,
            MAX_CONTACTS + debris * CONTACTS_PER_DEBRIS, this.broadPhaseLayers, this.broadPhaseFilter, this.pairFilter);
        this.system.setGravity(0F, -EARTH_GRAVITY, 0F);
        this.bodies = this.system.getBodyInterface();

        this.temp = new TempAllocatorImplWithMallocFallback(TEMP_ALLOCATOR_BYTES);

        this.jobs = new JobSystemSingleThreaded(JOB_QUEUE);
    }

    public PhysicsSystem getSystem()
    {
        this.finishStep();

        return this.system;
    }

    public BodyInterface getBodies()
    {
        this.finishStep();

        return this.bodies;
    }

    public int getBodyCount()
    {
        return this.running != null ? this.runningBodies : this.system.getNumBodies();
    }

    public void setGravity(float strength)
    {
        this.finishStep();
        this.system.setGravity(0F, -strength, 0F);
    }

    public void setCollisionSteps(int steps)
    {
        this.collisionSteps = Math.max(1, steps);
    }

    public int getCollisionSteps()
    {
        return this.collisionSteps;
    }

    public void optimize()
    {
        this.finishStep();
        this.system.optimizeBroadPhase();
    }

    public void setSpeed(float speed)
    {
        this.speed = Float.isFinite(speed) ? Math.max(0.1F, Math.min(4F, speed)) : 1F;
    }

    public float getDeltaTime()
    {
        return TICK * this.speed;
    }

    public int getIntegrationSteps()
    {
        return Math.max(this.collisionSteps, (int) Math.ceil(this.collisionSteps * this.speed));
    }

    public void step()
    {
        this.finishStep();

        JobSystem jobs = this.jobs();
        long start = System.nanoTime();

        this.step(jobs);
        this.learn(System.nanoTime() - start, this.teaches);
    }

    public void beginStep()
    {
        this.finishStep();

        ExecutorService background = PhysicsThreads.background();

        if (background == null)
        {
            this.step();

            return;
        }

        JobSystem jobs = this.jobs();
        float delta = this.getDeltaTime();
        int steps = this.getIntegrationSteps();
        boolean pooled = jobs != this.jobs;

        this.runningBodies = this.system.getNumBodies();
        this.runningTeaches = this.teaches;

        if (pooled)
        {
            PhysicsThreads.poolToBackground();
        }

        try
        {
            this.running = background.submit(() ->
            {
                try
                {
                    long start = System.nanoTime();

                    this.system.update(delta, steps, this.temp, jobs);

                    return System.nanoTime() - start;
                }
                finally
                {
                    if (pooled)
                    {
                        PhysicsThreads.poolBack();
                    }
                }
            });
        }
        catch (RuntimeException e)
        {
            if (pooled)
            {
                PhysicsThreads.poolBack();
            }

            throw e;
        }
    }

    public void finishStep()
    {
        Future<Long> running = this.running;

        if (running == null)
        {
            return;
        }

        try
        {
            this.learn(PhysicsThreads.await(running), this.runningTeaches);
        }
        finally
        {
            this.running = null;
        }
    }

    public boolean isStepping()
    {
        return this.running != null;
    }

    private JobSystem jobs()
    {
        this.teaches = true;

        if (!PhysicsThreads.allowed())
        {
            this.threads.reset();

            return this.jobs;
        }

        if (this.threads.pooled())
        {
            if (PhysicsThreads.poolInBackground())
            {
                this.teaches = false;

                return this.jobs;
            }

            JobSystem pool = PhysicsThreads.pool();

            if (pool != null)
            {
                return pool;
            }

            this.threads.reset();
        }

        return this.jobs;
    }

    private void learn(long nanoseconds, boolean teaches)
    {
        double milliseconds = nanoseconds / 1_000_000D;

        this.cost = PhysicsThreads.average(this.cost, milliseconds);

        if (teaches && PhysicsThreads.allowed())
        {
            this.threads.learn(milliseconds);
        }
    }

    public boolean isThreaded()
    {
        return this.threads.pooled();
    }

    public double getStepCost()
    {
        return this.cost;
    }

    public void step(JobSystem jobs)
    {
        this.finishStep();
        this.system.update(this.getDeltaTime(), this.getIntegrationSteps(), this.temp, jobs);
    }

    public byte[] saveState()
    {
        this.finishStep();

        try (StateRecorderImpl recorder = new StateRecorderImpl())
        {
            this.system.saveState(recorder);

            return recorder.getData();
        }
    }

    public boolean restoreState(byte[] state)
    {
        this.finishStep();

        try (StateRecorderImpl recorder = new StateRecorderImpl())
        {
            recorder.writeBytes(state);

            return this.system.restoreState(recorder);
        }
    }

    @Override
    public void close()
    {
        if (this.closed)
        {
            return;
        }

        this.closed = true;

        try
        {
            this.finishStep();
        }
        catch (RuntimeException e)
        {
        }

        this.system.close();
        this.jobs.close();
        this.temp.close();
        this.broadPhaseFilter.close();
        this.broadPhaseLayers.close();
        this.pairFilter.close();
    }
}
