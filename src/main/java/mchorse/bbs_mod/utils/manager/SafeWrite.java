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

    public static void write(IDataStorage storage, File file, MapType data) throws IOException
    {
        File parent = file.getParentFile();

        if (parent != null && !parent.exists() && !parent.mkdirs() && !parent.exists())
        {
            throw new IOException("Can't create the folder " + parent);
        }

        File temp = new File(parent, file.getName() + TEMP);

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
