package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.client.BBSRendering;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;

import java.io.File;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

public final class RecapJournal
{
    private static final DateTimeFormatter NAME_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH.mm");
    private static boolean startupCleaned;

    public record Recoverable(String id, String worldName, int ticks, int slices, long created, File dir, MapType journal)
    {}

    private RecapJournal()
    {}

    public static List<Recoverable> scan()
    {
        if (!startupCleaned)
        {
            startupCleaned = true;
            sweepStaleArtifacts();
        }

        List<Recoverable> crashed = new ArrayList<>();
        File root = RecapSpool.activeRoot();
        File[] dirs = root.isDirectory() ? root.listFiles(File::isDirectory) : null;

        if (dirs == null)
        {
            return crashed;
        }

        for (File dir : dirs)
        {
            String activeId = RecapRecorder.activeSessionId();

            if (activeId != null && activeId.equals(dir.getName()))
            {
                continue;
            }

            File journalFile = new File(dir, "journal.json");
            MapType journal = RecapSpool.readMapWithBackup(journalFile);

            if (journal == null)
            {
                File[] anySlices = dir.listFiles((d, n) -> n.endsWith(".dat"));

                if (anySlices == null || anySlices.length == 0)
                {
                    RecapSpool.deleteDirectory(dir);
                }

                continue;
            }

            long pid = journal.getLong("pid", -1L);

            if (RecapSpool.isOtherProcessAlive(pid))
            {
                continue;
            }

            int slices = countValidSlices(dir, journal.getInt("slices", 0));

            if (slices <= 0)
            {
                RecapSpool.deleteDirectory(dir);

                continue;
            }

            boolean cleanStop = journal.getBool("clean_stop", false);

            if (cleanStop)
            {
                recoverInternal(dir, journal, slices);
            }
            else
            {
                String id = journal.getString("id", dir.getName());
                String worldName = journal.getString("world_name", "World");
                int ticks = Math.max(1, journal.getInt("ticks", slices * RecapSpool.SLICE_TICKS));
                long created = journal.getLong("created", dir.lastModified());

                crashed.add(new Recoverable(id, worldName, ticks, slices, created, dir, journal));
            }
        }

        return crashed;
    }

    public static RecapRecord recover(Recoverable item)
    {
        if (item == null || !item.dir.isDirectory())
        {
            return null;
        }

        int slices = countValidSlices(item.dir, item.slices);

        return slices <= 0 ? null : recoverInternal(item.dir, item.journal, slices);
    }

    public static void discard(Recoverable item)
    {
        if (item != null && item.dir != null)
        {
            RecapSpool.deleteDirectory(item.dir);
        }
    }

    private static int countValidSlices(File dir, int declared)
    {
        int valid = 0;
        int max = Math.max(declared, 1024);

        for (int i = 0; i < max; i++)
        {
            File slice = RecapSpool.Session.sliceFile(dir, i);

            if (slice.isFile() && slice.length() > 16L)
            {
                valid = i + 1;
            }
            else
            {
                break;
            }
        }

        return valid;
    }

    private static RecapRecord recoverInternal(File dir, MapType journal, int sliceCount)
    {
        try
        {
            RecapRecord existing = RecapStore.get(journal.getString("id", ""));
            RecapRecord record = existing != null ? existing : new RecapRecord();

            if (existing == null)
            {
                String candidate = journal.getString("id", "");

                if (!candidate.isEmpty() && RecapStore.get(candidate) == null)
                {
                    record.id = candidate;
                }

                long created = journal.getLong("created", System.currentTimeMillis());
                String worldName = journal.getString("world_name", "World");
                LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(created), ZoneId.systemDefault());

                record.name = worldName + " " + dt.format(NAME_DATE);
                record.worldKey = journal.getString("world_key", "");
                record.worldName = worldName;
                record.worldTarget = journal.getString("world_target", "");
                record.singleplayer = journal.getBool("singleplayer", true);
                record.created = created;
                record.instant = false;
                record.ticks = Math.max(1, journal.getInt("ticks", sliceCount * RecapSpool.SLICE_TICKS));
                record.dimensions.copy(RecapDimensions.fromData(journal.getMap("dimensions")));

                for (BaseType m : journal.getList("markers"))
                {
                    if (BaseType.isNumeric(m))
                    {
                        record.addMarker(m.asNumeric().intValue());
                    }
                }

                if (!RecapStore.save(record))
                {
                    return null;
                }
            }

            RecapStore.consolidateSessionSyncOrAsync(record, dir, sliceCount, true);

            return record;
        }
        catch (Throwable e)
        {
            BBSMod.LOGGER.error("Recap session could not be recovered from " + dir.getName(), e);

            return null;
        }
    }

    private static void sweepTemporary(File folder, long cutoff)
    {
        File[] tmps = folder.listFiles((d, name) -> name.endsWith(".tmp"));

        if (tmps != null)
        {
            for (File tmp : tmps)
            {
                if (tmp.lastModified() < cutoff)
                {
                    tmp.delete();
                }
            }
        }
    }

    private static void sweepStaleArtifacts()
    {
        try
        {
            long cutoff = System.currentTimeMillis() - 60_000L;

            for (File home : RecapStore.homes())
            {
                sweepTemporary(home, cutoff);

                File[] folders = home.listFiles((file) -> file.isDirectory() && !file.getName().startsWith("."));

                if (folders != null)
                {
                    for (File folder : folders)
                    {
                        sweepTemporary(folder, cutoff);
                    }
                }
            }

            File videos = BBSRendering.getVideoFolder();
            File[] wavs = videos.isDirectory() ? videos.listFiles((d, name) -> name.endsWith(".wav")) : null;
            long wavCutoff = System.currentTimeMillis() - 3_600_000L;

            if (wavs != null)
            {
                for (File wav : wavs)
                {
                    if (wav.lastModified() < wavCutoff && wav.getName().matches("\\d{4}-\\d{2}-\\d{2}_.*\\.wav"))
                    {
                        wav.delete();
                    }
                }
            }
        }
        catch (Throwable ignored)
        {}
    }
}
