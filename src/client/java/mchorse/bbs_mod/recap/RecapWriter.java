package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSMod;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;

public final class RecapWriter
{
    @FunctionalInterface
    public interface Job
    {
        boolean write(File into) throws IOException;
    }

    @FunctionalInterface
    public interface DataTask
    {
        boolean run() throws Exception;
    }

    private static final ExecutorService TEXT = writer("BBS Recap writer");
    private static final ExecutorService DATA = writer("BBS Recap data writer");

    private static ExecutorService writer(String name)
    {
        return Executors.newSingleThreadExecutor((runnable) ->
        {
            Thread thread = new Thread(runnable, name);

            thread.setDaemon(true);
            thread.setPriority(Thread.NORM_PRIORITY - 1);

            return thread;
        });
    }

    private static ExecutorService executorOf(File file)
    {
        return file.getName().endsWith(".json") ? TEXT : DATA;
    }

    private static final Map<File, Integer> generations = new HashMap<>();
    private static final Map<File, CompletableFuture<Boolean>> pending = new HashMap<>();
    private static boolean closed;

    private RecapWriter()
    {}

    private static File key(File file)
    {
        return file.getAbsoluteFile();
    }

    public static synchronized CompletableFuture<Boolean> write(File target, Job job, Consumer<Boolean> done)
    {
        File file = key(target);

        if (closed)
        {
            boolean written = run(file, job);

            if (done != null)
            {
                done.accept(written);
            }

            return CompletableFuture.completedFuture(written);
        }

        int generation = generations.getOrDefault(file, 0) + 1;

        generations.put(file, generation);

        CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() ->
        {
            synchronized (RecapWriter.class)
            {
                if (generations.getOrDefault(file, 0) != generation)
                {
                    return true;
                }
            }

            return run(file, job);
        }, executorOf(file));

        pending.put(file, future);
        future.whenComplete((written, error) ->
        {
            synchronized (RecapWriter.class)
            {
                if (pending.get(file) == future)
                {
                    pending.remove(file);
                }
            }

            if (done != null)
            {
                boolean ok = error == null && Boolean.TRUE.equals(written);

                net.minecraft.client.MinecraftClient.getInstance().execute(() -> done.accept(ok));
            }
        });

        return future;
    }

    public static synchronized CompletableFuture<Boolean> writeData(File keyFile, DataTask task)
    {
        File file = key(keyFile);

        if (closed)
        {
            return CompletableFuture.completedFuture(runDataTask(file, task));
        }

        CompletableFuture<Boolean> future = CompletableFuture.supplyAsync(() -> runDataTask(file, task), DATA);

        pending.put(file, future);
        future.whenComplete((written, error) ->
        {
            synchronized (RecapWriter.class)
            {
                if (pending.get(file) == future)
                {
                    pending.remove(file);
                }
            }
        });

        return future;
    }

    private static boolean runDataTask(File file, DataTask task)
    {
        try
        {
            return task.run();
        }
        catch (Throwable e)
        {
            BBSMod.LOGGER.error("Recap data task failed for " + file.getName(), e);

            return false;
        }
    }

    private static boolean run(File file, Job job)
    {
        File folder = file.getParentFile();
        File temporary = new File(folder, file.getName() + ".tmp");

        try
        {
            if (folder != null)
            {
                folder.mkdirs();
            }

            if (!job.write(temporary))
            {
                temporary.delete();

                return false;
            }

            if (file.getName().endsWith(".json") && file.isFile())
            {
                File backup = new File(folder, file.getName() + ".bak");

                try
                {
                    Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                catch (IOException ignored)
                {}
            }

            try
            {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            }
            catch (AtomicMoveNotSupportedException e)
            {
                Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }

            return true;
        }
        catch (Throwable e)
        {
            BBSMod.LOGGER.error("Recap could not write " + file.getName(), e);
            temporary.delete();

            return false;
        }
    }

    public static synchronized boolean isPending(File file)
    {
        return pending.containsKey(key(file));
    }

    public static synchronized boolean isPendingAny(Predicate<File> which)
    {
        return pending.keySet().stream().anyMatch(which);
    }

    public static void await(File file)
    {
        CompletableFuture<Boolean> future;

        synchronized (RecapWriter.class)
        {
            future = pending.get(key(file));
        }

        join(future);
    }

    public static void awaitAll(Predicate<File> which)
    {
        CompletableFuture<?>[] futures;

        synchronized (RecapWriter.class)
        {
            futures = pending.entrySet().stream().filter((entry) -> which.test(entry.getKey())).map(Map.Entry::getValue).toArray(CompletableFuture[]::new);
        }

        for (CompletableFuture<?> future : futures)
        {
            join(future);
        }
    }

    private static void join(CompletableFuture<?> future)
    {
        if (future == null)
        {
            return;
        }

        try
        {
            future.get(60, TimeUnit.SECONDS);
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("A recap write took too long to wait for", e);
        }
    }

    public static void shutdown()
    {
        synchronized (RecapWriter.class)
        {
            if (closed)
            {
                return;
            }

            closed = true;
        }

        TEXT.shutdown();
        DATA.shutdown();

        try
        {
            if (!TEXT.awaitTermination(30, TimeUnit.SECONDS) || !DATA.awaitTermination(120, TimeUnit.SECONDS))
            {
                BBSMod.LOGGER.error("Recap files were still being written when the game closed");
            }
        }
        catch (InterruptedException e)
        {
            Thread.currentThread().interrupt();
        }
    }
}
