package mchorse.bbs_mod.utils.manager;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.manager.storage.IDataStorage;
import mchorse.bbs_mod.utils.manager.storage.JSONLikeStorage;
import org.slf4j.Logger;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

public class BackupStore
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy_MM_dd_HH_mm_ss");
    private static final String MANUAL = ".manual";
    private static final String META = ".meta";
    private static final String CURRENT = ".current";

    public static final int KEEP_RECENT = 10;
    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;
    private static final int LABEL_LENGTH = 80;

    private final String extension;
    private final IDataStorage storage;
    private final Function<MapType, MapType> summarizer;
    private final IDataStorage metaStorage = new JSONLikeStorage().json();

    public BackupStore(String extension, IDataStorage storage, Function<MapType, MapType> summarizer)
    {
        this.extension = extension;
        this.storage = storage;
        this.summarizer = summarizer;
    }


    public void backUp(File file, int days)
    {
        if (file == null || !file.isFile())
        {
            return;
        }

        File folder = this.folder(file);
        String name = this.name(file);

        try
        {
            folder.mkdirs();

            Entry newest = this.newest(folder, name);

            if (newest == null || Files.mismatch(newest.file.toPath(), file.toPath()) != -1L)
            {
                File backup = new File(folder, name + "." + LocalDateTime.now().format(STAMP) + this.extension);
                File current = new File(folder, name + CURRENT + META);

                Files.copy(file.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);

                if (current.isFile())
                {
                    Files.move(current.toPath(), meta(backup).toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
            }

            this.prune(folder, name, days);
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to back up " + file + " before saving!", e);
        }
    }

    public void saved(File file, MapType data)
    {
        if (file == null || this.summarizer == null)
        {
            return;
        }

        try
        {
            MapType meta = this.summary(data);

            if (meta != null)
            {
                File folder = this.folder(file);

                folder.mkdirs();
                this.metaStorage.save(new File(folder, this.name(file) + CURRENT + META), meta);
            }
        }
        catch (Exception e)
        {
            LOGGER.warn("Failed to remember the summary of " + file, e);
        }
    }

    public boolean backUpManually(File file, MapType data, String label)
    {
        if (file == null || data == null)
        {
            return false;
        }

        File folder = this.folder(file);
        File backup = new File(folder, this.name(file) + "." + LocalDateTime.now().format(STAMP) + MANUAL + this.extension);

        try
        {
            folder.mkdirs();
            SafeWrite.write(this.storage, backup, data);

            MapType meta = this.summary(data);

            if (meta == null)
            {
                meta = new MapType();
            }

            meta.putString("label", cleanLabel(label));
            this.metaStorage.save(meta(backup), meta);

            return true;
        }
        catch (Exception e)
        {
            LOGGER.error("Failed to write a manual backup of " + file, e);

            return false;
        }
    }


    public List<BackupInfo> list(String id, File file)
    {
        List<BackupInfo> infos = new ArrayList<>();

        if (file == null || file.getParentFile() == null)
        {
            return infos;
        }

        String name = this.name(file);
        String prefix = id.substring(0, id.length() - name.length()) + "_" + name + "/";

        for (Entry entry : this.entries(this.folder(file), name))
        {
            BackupInfo info = new BackupInfo();
            String fileName = entry.file.getName();

            info.key = prefix + fileName.substring(0, fileName.length() - this.extension.length());
            info.time = entry.time;
            info.size = entry.file.length();
            info.manual = entry.manual;

            this.describe(entry.file, info);
            infos.add(info);
        }

        infos.sort(Comparator.comparingLong((BackupInfo info) -> info.time).reversed());

        return infos;
    }

    public List<String> keys(String id, File file)
    {
        return this.list(id, file).stream().map((info) -> info.key).toList();
    }

    private void describe(File backup, BackupInfo info)
    {
        File metaFile = meta(backup);
        MapType meta = null;

        if (metaFile.isFile())
        {
            try
            {
                meta = this.metaStorage.load(metaFile);
            }
            catch (Exception e)
            {
                meta = null;
            }
        }

        if (meta == null && this.summarizer != null)
        {
            try
            {
                meta = this.summary(this.storage.load(backup));
            }
            catch (Exception e)
            {
                meta = new MapType();
                meta.putBool("readable", false);
            }

            if (meta != null)
            {
                try
                {
                    this.metaStorage.save(metaFile, meta);
                }
                catch (Exception e)
                {
                    LOGGER.warn("Failed to keep the summary of " + backup, e);
                }
            }
        }

        if (meta != null)
        {
            info.label = meta.getString("label", "");
            info.readable = meta.getBool("readable", true);
            info.summarized = meta.has("actors");
            info.actors = meta.getInt("actors");
            info.clips = meta.getInt("clips");
            info.duration = meta.getInt("duration");
        }
    }

    private MapType summary(MapType data)
    {
        if (this.summarizer == null || data == null)
        {
            return null;
        }

        return this.summarizer.apply(data);
    }


    private void prune(File folder, String name, int days)
    {
        List<Entry> automatic = new ArrayList<>();

        for (Entry entry : this.entries(folder, name))
        {
            if (!entry.manual)
            {
                automatic.add(entry);
            }
        }

        automatic.sort(Comparator.comparingLong((Entry entry) -> entry.time).reversed());

        long now = System.currentTimeMillis();
        long keepFor = Math.max(1, days) * DAY;
        Set<String> buckets = new HashSet<>();

        for (int i = 0; i < automatic.size(); i++)
        {
            Entry entry = automatic.get(i);

            if (i < KEEP_RECENT)
            {
                continue;
            }

            String bucket = bucket(entry.time, now - entry.time, entry.legacy ? Long.MAX_VALUE : keepFor);

            if (bucket != null && buckets.add(bucket))
            {
                continue;
            }

            delete(entry.file);
        }
    }

    private static String bucket(long time, long age, long keepFor)
    {
        if (age < HOUR)
        {
            return "m" + time / (10 * MINUTE);
        }

        if (age < DAY)
        {
            return "h" + time / HOUR;
        }

        if (age < keepFor)
        {
            return "d" + LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(time), ZoneId.systemDefault()).toLocalDate();
        }

        return null;
    }

    private static void delete(File backup)
    {
        if (!backup.delete() && backup.exists())
        {
            LOGGER.warn("Failed to remove old backup " + backup);
        }

        File meta = meta(backup);

        if (meta.exists())
        {
            meta.delete();
        }
    }


    private Entry newest(File folder, String name)
    {
        Entry newest = null;

        for (Entry entry : this.entries(folder, name))
        {
            if (newest == null || entry.time > newest.time)
            {
                newest = entry;
            }
        }

        return newest;
    }

    private List<Entry> entries(File folder, String name)
    {
        List<Entry> entries = new ArrayList<>();
        File[] files = folder.listFiles((f) -> f.isFile() && f.getName().startsWith(name + ".") && f.getName().endsWith(this.extension));

        if (files == null)
        {
            return entries;
        }

        for (File file : files)
        {
            String rest = file.getName().substring(name.length() + 1, file.getName().length() - this.extension.length());
            boolean manual = rest.endsWith(MANUAL);

            if (manual)
            {
                rest = rest.substring(0, rest.length() - MANUAL.length());
            }

            long time = parseStamp(rest);

            if (time < 0L)
            {
                continue;
            }

            entries.add(new Entry(file, time, manual, rest.split("_").length < 6));
        }

        return entries;
    }

    static long parseStamp(String stamp)
    {
        String[] parts = stamp.split("_");

        if (parts.length < 4 || parts.length > 6)
        {
            return -1L;
        }

        try
        {
            int year = Integer.parseInt(parts[0]);
            int month = Integer.parseInt(parts[1]);
            int day = Integer.parseInt(parts[2]);
            int hour = Integer.parseInt(parts[3]);
            int minute = parts.length > 4 ? Integer.parseInt(parts[4]) : 0;
            int second = parts.length > 5 ? Integer.parseInt(parts[5]) : 0;

            return LocalDate.of(year, month, day).atTime(hour, minute, second).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        catch (Exception e)
        {
            return -1L;
        }
    }

    private File folder(File file)
    {
        return new File(file.getParentFile(), "_" + this.name(file));
    }

    private String name(File file)
    {
        return file.getName().substring(0, file.getName().length() - this.extension.length());
    }

    private static File meta(File backup)
    {
        return new File(backup.getParentFile(), backup.getName() + META);
    }

    public static String cleanLabel(String label)
    {
        if (label == null)
        {
            return "";
        }

        String clean = label.replaceAll("\\p{Cntrl}", " ").trim();

        return clean.length() > LABEL_LENGTH ? clean.substring(0, LABEL_LENGTH) : clean;
    }

    private record Entry(File file, long time, boolean manual, boolean legacy)
    {}
}
