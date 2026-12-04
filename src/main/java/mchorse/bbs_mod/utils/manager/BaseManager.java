package mchorse.bbs_mod.utils.manager;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.data.migration.IDataMigration;
import mchorse.bbs_mod.data.migration.SaveVersion;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.manager.storage.IDataStorage;
import mchorse.bbs_mod.utils.manager.storage.JSONLikeStorage;
import org.slf4j.Logger;

import java.io.File;
import java.util.Comparator;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;

public abstract class BaseManager <T extends ValueGroup> extends FolderManager<T>
{
    private static final Logger LOGGER = LogUtils.getLogger();

    protected IDataStorage storage = new JSONLikeStorage();
    protected boolean backUps;
    private BackupStore backupStore;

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

    protected MapType summarize(MapType data)
    {
        return null;
    }

    private BackupStore backups()
    {
        if (this.backupStore == null)
        {
            this.backupStore = new BackupStore(this.getExtension(), this.storage, this::summarize);
        }

        return this.backupStore;
    }

    public List<String> getBackupKeys(String id)
    {
        return this.backUps ? this.backups().keys(id, this.getFile(id)) : List.of();
    }

    public List<BackupInfo> getBackups(String id)
    {
        return this.backUps ? this.backups().list(id, this.getFile(id)) : List.of();
    }

    public boolean backUpManually(String id, MapType data, String label)
    {
        if (!this.backUps || data == null)
        {
            return false;
        }

        SaveVersion.stamp(data);

        return this.backups().backUpManually(this.getFile(id), data, label);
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

        if (this.backUps)
        {
            this.backups().backUp(file, BBSSettings.editorBackupDays == null ? 30 : BBSSettings.editorBackupDays.get());
        }

        try
        {
            SafeWrite.write(this.storage, file, data);
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to save \"" + id + "\" to " + file + "! The previous version was kept.", e);

            return false;
        }

        if (this.backUps)
        {
            this.backups().saved(file, data);
        }

        return true;
    }
}