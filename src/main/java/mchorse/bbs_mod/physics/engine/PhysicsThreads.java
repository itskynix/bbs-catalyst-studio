package mchorse.bbs_mod.physics.engine;

import com.github.stephengold.joltjni.JobSystem;
import com.github.stephengold.joltjni.JobSystemThreadPool;
import mchorse.bbs_mod.physics.BBSPhysics;
import mchorse.bbs_mod.physics.BBSPhysicsSettings;

import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

public final class PhysicsThreads
{
    private static final int MAX_BARRIERS = 8;

    private static JobSystemThreadPool pool;
    private static boolean unavailable;

    private static ExecutorService background;
    private static boolean backgroundUnavailable;

    private static final AtomicInteger POOL_IN_BACKGROUND = new AtomicInteger();

    private PhysicsThreads()
    {}

    public static int workers()
    {
        int processors = Runtime.getRuntime().availableProcessors();

        return processors <= 2 ? 0 : Math.min(4, Math.max(1, processors / 4));
    }

    public static boolean allowed()
    {
        return !unavailable && switchedOn() && workers() > 0;
    }

    public static boolean backgroundAllowed()
    {
        return !backgroundUnavailable && switchedOn() && Runtime.getRuntime().availableProcessors() > 2;
    }

    private static boolean switchedOn()
    {
        return BBSPhysicsSettings.threads == null || BBSPhysicsSettings.threads.get();
    }

    static synchronized JobSystem pool()
    {
        if (pool == null && !unavailable)
        {
            try
            {
                pool = new JobSystemThreadPool(PhysicsWorld.JOB_QUEUE, MAX_BARRIERS, workers());

                BBSPhysics.LOGGER.info("Heavy physics scenes step on {} worker threads.", workers());
            }
            catch (Throwable e)
            {
                unavailable = true;

                BBSPhysics.LOGGER.warn("Physics worker threads could not be started; every scene steps on one thread.", e);
            }
        }

        return pool;
    }

    static synchronized ExecutorService background()
    {
        if (background == null && !backgroundUnavailable)
        {
            try
            {
                background = Executors.newSingleThreadExecutor((task) ->
                {
                    Thread thread = new Thread(task, "BBS Physics step");

                    thread.setDaemon(true);
                    thread.setPriority(Thread.NORM_PRIORITY);

                    return thread;
                });
            }
            catch (Throwable e)
            {
                backgroundUnavailable = true;

                BBSPhysics.LOGGER.warn("The physics background thread could not be started; every step is taken on the thread that asks for it.", e);
            }
        }

        return background;
    }

    static void poolToBackground()
    {
        POOL_IN_BACKGROUND.incrementAndGet();
    }

    static void poolBack()
    {
        POOL_IN_BACKGROUND.decrementAndGet();
    }

    static boolean poolInBackground()
    {
        return POOL_IN_BACKGROUND.get() > 0;
    }

    static long await(Future<Long> step)
    {
        boolean interrupted = false;

        try
        {
            while (true)
            {
                try
                {
                    return step.get();
                }
                catch (InterruptedException e)
                {
                    interrupted = true;
                }
                catch (ExecutionException e)
                {
                    if (e.getCause() instanceof RuntimeException cause)
                    {
                        throw cause;
                    }

                    if (e.getCause() instanceof Error cause)
                    {
                        throw cause;
                    }

                    throw new IllegalStateException("A physics step failed in the background", e.getCause());
                }
            }
        }
        finally
        {
            if (interrupted)
            {
                Thread.currentThread().interrupt();
            }
        }
    }

    public static double average(double average, double sample)
    {
        return average <= 0D ? sample : average + (Math.min(sample, Math.max(average * 3D, 0.05D)) - average) / 4D;
    }

    public static final class Choice
    {
        public static final double TRY_ABOVE = 0.6D;

        public static final double BACK_BELOW = 0.25D;

        public static final int SETTLE = 8;

        private boolean pooled;
        private double cost;
        private int steps;

        private double trial = Double.NaN;

        private double tryAbove = TRY_ABOVE;

        public boolean pooled()
        {
            return this.pooled;
        }

        public void learn(double milliseconds)
        {
            this.cost = this.steps == 0 ? milliseconds : average(this.cost, milliseconds);
            this.steps += 1;

            if (this.steps < SETTLE)
            {
                return;
            }

            if (!this.pooled)
            {
                if (this.cost > this.tryAbove)
                {
                    this.trial = this.cost;
                    this.change(true);
                }
            }
            else if (!Double.isNaN(this.trial))
            {
                if (this.cost > this.trial * 0.9D)
                {
                    this.tryAbove = this.trial * 1.5D;
                    this.change(false);
                }

                this.trial = Double.NaN;
            }
            else if (this.cost < BACK_BELOW)
            {
                this.tryAbove = TRY_ABOVE;
                this.change(false);
            }
        }

        public void reset()
        {
            this.change(false);
            this.trial = Double.NaN;
            this.tryAbove = TRY_ABOVE;
        }

        private void change(boolean pooled)
        {
            this.pooled = pooled;
            this.steps = 0;
        }
    }
}
