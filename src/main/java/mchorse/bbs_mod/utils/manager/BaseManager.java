package mchorse.bbs_mod.utils.manager;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.migration.IDataMigration;
import mchorse.bbs_mod.data.migration.SaveVersion;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.StringUtils;
import mchorse.bbs_mod.utils.manager.storage.IDataStorage;
import mchorse.bbs_mod.utils.manager.storage.JSONLikeStorage;
import org.slf4j.Logger;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.function.Supplier;

public abstract class BaseManager <T extends ValueGroup> extends FolderManager<T>
{
    private static final Logger LOGGER = LogUtils.getLogger();

    protected IDataStorage storage = new JSONLikeStorage();
    protected boolean backUps;

    public BaseManager(Supplier<File> folder)
    {
        super(folder);
    }

    @Override
    public final T create(String id, MapType data)
    {
        T object = this.createData(id, data);

        object.setId(id);

        return object;
    }

    protected abstract T createData(String id, MapType mapType);

    protected List<IDataMigration> getMigrations()
    {
        return Collections.emptyList();
    }

    @Override
    public T load(String id)
    {
        try
        {
            File file = this.getFile(id);

            if (file == null || !file.exists())
            {
                return null;
            }

            MapType mapType = this.storage.load(file);

            if (!this.upgrade(id, mapType))
            {
                return null;
            }

            return this.create(id, mapType);
        }
        catch (java.io.FileNotFoundException e)
        {
            return null;
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to load \"" + id + "\" from " + this.getFile(id) + "!", e);
        }

        return null;
    }

    private boolean upgrade(String id, MapType data)
    {
        int version = SaveVersion.read(data);

        if (version > SaveVersion.CURRENT)
        {
            LOGGER.error(
                "Refusing to load \"" + id + "\": it was saved by a newer version of BBS (format " +
                version + ", this build understands " + SaveVersion.CURRENT + "). Opening it here " +
                "would drop everything this build doesn't know about. Update the mod to open it."
            );

            return false;
        }

        List<IDataMigration> migrations = this.getMigrations().stream()
            .filter((migration) -> migration.getVersion() >= version)
            .sorted(Comparator.comparingInt(IDataMigration::getVersion))
            .toList();

        if (!migrations.isEmpty())
        {
            LOGGER.info("Converting \"" + id + "\" from format " + version + " to " + SaveVersion.CURRENT + "...");

            for (IDataMigration migration : migrations)
            {
                migration.migrate(data);
            }
        }

        return true;
    }

    public List<String> getBackupKeys(String id)
    {
        if (!this.backUps)
        {
            return List.of();
        }

        File original = this.getFile(id);

        if (original == null)
        {
            return List.of();
        }

        String name = original.getName().substring(0, original.getName().length() - this.getExtension().length());
        File parent = original.getParentFile();

        if (parent == null)
        {
            return List.of();
        }

        File folder = new File(parent, "_" + name);
        File[] files = folder.listFiles((file) -> file.isFile()
            && file.getName().startsWith(name + ".") && this.isData(file));

        if (files == null)
        {
            return List.of();
        }

        String prefix = id.substring(0, id.length() - name.length()) + "_" + name + "/";

        return Arrays.stream(files)
            .map((file) -> prefix + file.getName().substring(0, file.getName().length() - this.getExtension().length()))
            .sorted(Comparator.reverseOrder())
            .toList();
    }

    @Override
    public boolean save(String id, MapType data)
    {
        File file = this.getFile(id);

        if (file == null)
        {
            return false;
        }

        SaveVersion.stamp(data);

        try
        {
            if (this.backUps)
            {
                File parent = file.getParentFile();

                if (parent != null)
                {
                    String path = parent.getAbsolutePath();
                    Date date = new Date();
                    String backupFileName = new SimpleDateFormat("yyyy_MM_dd_HH").format(date);

                    if (BBSSettings.editorMinutesBackup.get())
                    {
                        String minutes = new SimpleDateFormat("mm").format(date);
                        int m = (int) Math.floor(Integer.parseInt(minutes) / 10F);

                        backupFileName += "_" + m + "0";
                    }

                    String filename = StringUtils.fileName(id);
                    File backupFile = new File(path, "_" + filename + "/" + filename + "." + backupFileName + this.getExtension());

                    backupFile.getParentFile().mkdirs();

                    if (file.exists())
                    {
                        Files.copy(file.toPath(), backupFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                    }
                }
            }
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to back up \"" + id + "\" before saving!", e);
        }

        try
        {
            File parent = file.getParentFile();

            if (parent != null && !parent.exists())
            {
                if (!parent.mkdirs() && !parent.exists())
                {
                    LOGGER.warn("Failed to create parent directories for \"" + id + "\" at " + parent.getAbsolutePath());
                }
            }

            this.storage.save(file, data);

            return true;
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to save \"" + id + "\" to " + file + "!", e);
        }

        return false;
    }
}