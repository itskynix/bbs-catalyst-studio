package mchorse.bbs_mod.cubic.model;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

public class ModelSetupQueue
{
    private static final long BUDGET_NANOS = 4_000_000L;

    private static final Queue<Runnable> QUEUE = new ConcurrentLinkedQueue<>();

    public static void add(Runnable task)
    {
        QUEUE.add(task);
    }

    public static void drain()
    {
        if (QUEUE.isEmpty())
        {
            return;
        }

        long start = System.nanoTime();
        Runnable task;

        while ((task = QUEUE.poll()) != null)
        {
            try
            {
                task.run();
            }
            catch (Exception e)
            {
                e.printStackTrace();
            }

            if (System.nanoTime() - start >= BUDGET_NANOS)
            {
                break;
            }
        }
    }
}
