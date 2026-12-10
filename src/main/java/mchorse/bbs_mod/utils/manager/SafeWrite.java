package mchorse.bbs_mod.utils.manager;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.manager.storage.IDataStorage;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public class SafeWrite
{
    public static final String TEMP = ".tmp";

    private static final java.util.concurrent.ConcurrentHashMap<String, Object> LOCKS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void write(IDataStorage storage, File file, MapType data) throws IOException
    {
        Object lock = LOCKS.computeIfAbsent(file.getAbsolutePath(), (path) -> new Object());

        synchronized (lock)
        {
            writeLocked(storage, file, data);
        }
    }

    private static void writeLocked(IDataStorage storage, File file, MapType data) throws IOException
    {
        File parent = file.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists())
        {
            throw new IOException("Can't create the folder " + parent);
        }

        File temp = new File(parent, file.getName() + "." + Long.toHexString(System.nanoTime()) + TEMP);

        try
        {
            storage.save(temp, data);

            if (storage.load(temp) == null)
            {
                throw new IOException("The written file reads back empty: " + temp);
            }

            try
            {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            }
            catch (AtomicMoveNotSupportedException e)
            {
                Files.move(temp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        }
        catch (IOException | RuntimeException e)
        {
            temp.delete();

            throw e instanceof IOException io ? io : new IOException("Failed to write " + file, e);
        }
    }
}
