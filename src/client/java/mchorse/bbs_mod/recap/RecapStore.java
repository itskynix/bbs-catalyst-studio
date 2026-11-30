package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import net.minecraft.client.MinecraftClient;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The recaps on this computer, a folder each, named after the recap: {@code recap.json} with the
 * camera, movement, blocks and sky in files next to it.
 *
 * <p><b>Where.</b> A single player recap lives in its world, {@code saves/<world>/recaps/<name>/};
 * a server's, or one whose world is not here, in {@code <game>/bbs_cs/recaps/<name>/}. Recaps kept
 * before folders, loose files named by their id in the latter, are read and kept where they are.</p>
 *
 * <p><b>Saving</b> takes a copy of what is saved on the game thread and leaves the writing to
 * {@link RecapWriter}, in the background and whole or not at all; reading a file waits for its
 * write first, so a recap opened right after it was saved reads back as saved.</p>
 */
public final class RecapStore
{
    private static final String EXTENSION = ".json";
    private static final String STEM = "recap";
    private static final String[] SIDES = {".track", ".motion", ".world", ".env", ".gear", ".mobs", ".sounds", ".particles", ".hud", ".base", ".pov"};

    private RecapStore()
    {}

    /** The folder of the game's own recaps; the running recordings wait inside it too. */
    public static File folder()
    {
        File folder = new File(MinecraftClient.getInstance().runDirectory, "bbs_cs/recaps");

        folder.mkdirs();

        return folder;
    }

    private static File saves()
    {
        return MinecraftClient.getInstance().getLevelStorage().getSavesDirectory().toFile();
    }

    /** Every folder recaps are kept in: the game's own and the one of each world that has any. */
    static List<File> homes()
    {
        List<File> homes = new ArrayList<>();
        File[] worlds = saves().listFiles(File::isDirectory);

        homes.add(folder());

        if (worlds != null)
        {
            for (File world : worlds)
            {
                File home = new File(world, "recaps");

                if (home.isDirectory())
                {
                    homes.add(home);
                }
            }
        }

        return homes;
    }

    /** Where a recap of this world goes: into the world when it is one of this computer's. */
    private static File home(boolean singleplayer, String target)
    {
        if (singleplayer && !target.isEmpty() && !target.equals(".") && !target.equals("..") && target.indexOf('/') < 0 && target.indexOf('\\') < 0)
        {
            File world = new File(saves(), target);

            if (world.isDirectory())
            {
                return new File(world, "recaps");
            }
        }

        return folder();
    }

    /** The name, numbered when a recap of that world already goes by it. */
    public static String freeName(boolean singleplayer, String target, String name)
    {
        return RecapFiles.freeName(home(singleplayer, target), name);
    }

    /** The folder to show for a recap, or for the current world when none is picked. */
    public static File folderOf(RecapRecord record)
    {
        if (record != null && record.folder != null && record.folder.isDirectory())
        {
            return record.folder;
        }

        RecapWorlds.Info info = RecapWorlds.current();
        File home = info == null ? folder() : home(info.singleplayer(), info.target());

        home.mkdirs();

        return home;
    }

    /** Every recap that can be read, the newest first. */
    public static List<RecapRecord> list()
    {
        RecapWriter.awaitAll((file) -> file.getName().endsWith(EXTENSION));

        List<RecapRecord> records = new ArrayList<>();
        File global = folder();

        for (File home : homes())
        {
            File[] children = home.listFiles();

            if (children == null)
            {
                continue;
            }

            for (File child : children)
            {
                String name = child.getName();
                RecapRecord record = null;

                if (child.isDirectory())
                {
                    /* Hidden ones are the running recordings */
                    if (!name.startsWith(".") && (new File(child, STEM + EXTENSION).isFile() || new File(child, STEM + EXTENSION + ".bak").isFile()))
                    {
                        record = load(child, STEM);
                    }
                }
                else if (home.equals(global) && name.endsWith(EXTENSION))
                {
                    record = load(home, name.substring(0, name.length() - EXTENSION.length()));
                }

                if (record != null)
                {
                    records.add(record);
                }
            }
        }

        records.sort(Comparator.comparingLong((RecapRecord r) -> r.created).reversed().thenComparing((r) -> r.id));

        return records;
    }

    public static RecapRecord get(String id)
    {
        if (id == null || id.isEmpty())
        {
            return null;
        }

        for (RecapRecord record : list())
        {
            if (record.id.equals(id))
            {
                return record;
            }
        }

        return null;
    }

    /** The recap read again from where it is, or found by its id when it has moved. */
    public static RecapRecord reload(RecapRecord record)
    {
        if (record.folder == null)
        {
            return get(record.id);
        }

        File main = file(record);

        RecapWriter.await(main);

        boolean there = main.isFile() || side(record, EXTENSION + ".bak").isFile();
        RecapRecord read = there ? load(record.folder, record.stem) : null;

        return read != null ? read : get(record.id);
    }

    private static RecapRecord load(File folder, String stem)
    {
        File file = new File(folder, stem + EXTENSION);

        try
        {
            MapType map = RecapSpool.readMapWithBackup(file);

            if (map == null)
            {
                return null;
            }

            boolean own = stem.equals(STEM);
            RecapRecord record = RecapRecord.fromData(own ? map.getString("id", folder.getName()) : stem, map);

            record.folder = folder;
            record.stem = stem;

            /* Inside a world, the recap is that world's, whatever the world's folder is called now */
            File home = own ? folder.getParentFile() : null;
            File world = home == null ? null : home.getParentFile();

            if (record.singleplayer && world != null && home.getName().equals("recaps") && saves().equals(world.getParentFile()))
            {
                record.worldTarget = world.getName();
                record.worldKey = "sp:" + world.getName();
            }

            return record;
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("A recap file could not be read: {}", file, e);
        }

        return null;
    }

    /** Gives a recap not yet on disk its id and its folder; false when none can be made. */
    private static boolean place(RecapRecord record)
    {
        if (record.id.isEmpty())
        {
            record.id = UUID.randomUUID().toString().substring(0, 8);
        }

        if (record.folder != null && record.stem.equals(STEM) && !record.folder.isDirectory())
        {
            /* Renamed since this copy was read */
            RecapRecord moved = get(record.id);

            record.folder = moved == null ? null : moved.folder;
            record.stem = moved == null ? STEM : moved.stem;
        }

        if (record.folder != null)
        {
            return true;
        }

        File made = RecapFiles.freeFolder(home(record.singleplayer, record.worldTarget), record.name, null);

        if (!made.mkdirs())
        {
            /* A world that cannot be written into still leaves the recap somewhere */
            made = RecapFiles.freeFolder(folder(), record.name, null);

            if (!made.mkdirs())
            {
                BBSMod.LOGGER.error("Recap could not make a folder for {}", record.name);

                return false;
            }
        }

        record.folder = made;
        record.stem = STEM;

        return true;
    }

    /**
     * Renames the recap's folder after the recap. Left for a later save while its large files are
     * still being written, or when the system holds the folder: the recap works under either name.
     */
    private static void follow(RecapRecord record)
    {
        if (!record.stem.equals(STEM))
        {
            return;
        }

        File from = record.folder;
        File to = RecapFiles.freeFolder(from.getParentFile(), record.name, from);

        if (to.getName().equals(from.getName()))
        {
            return;
        }

        File absolute = from.getAbsoluteFile();

        if (RecapWriter.isPendingAny((file) -> absolute.equals(file.getParentFile()) && !file.getName().endsWith(EXTENSION)))
        {
            return;
        }

        RecapWriter.awaitAll((file) -> absolute.equals(file.getParentFile()));

        try
        {
            Files.move(from.toPath(), to.toPath());
            record.folder = to;
        }
        catch (Exception e)
        {
            BBSMod.LOGGER.warn("A recap folder could not be renamed: {}", from, e);
        }
    }

    /** Saves the recap's own file in the background; false only when no folder can be made for it. */
    public static boolean save(RecapRecord record)
    {
        return save(record, null);
    }

    /** As {@link #save(RecapRecord)}, {@code done} hearing on the game thread whether it was written. */
    public static boolean save(RecapRecord record, Consumer<Boolean> done)
    {
        if (!place(record))
        {
            if (done != null)
            {
                done.accept(false);
            }

            return false;
        }

        follow(record);

        MapType data = record.toData();

        data.putString("id", record.id);

        RecapWriter.write(file(record), (into) ->
        {
            Files.writeString(into.toPath(), DataToString.toString(data, true), StandardCharsets.UTF_8);

            return true;
        }, done);

        return true;
    }

    public static boolean delete(RecapRecord record)
    {
        if (record.id.isEmpty() || record.folder == null)
        {
            return false;
        }

        File absolute = record.folder.getAbsoluteFile();

        /* A write still on its way would bring a deleted file back */
        RecapWriter.awaitAll((file) -> absolute.equals(file.getParentFile()));

        for (String extension : SIDES)
        {
            side(record, extension).delete();
            side(record, extension + ".tmp").delete();
        }

        side(record, EXTENSION + ".bak").delete();
        side(record, EXTENSION + ".tmp").delete();

        boolean deleted = file(record).delete();

        /* Only when empty: whatever else was put in the folder stays */
        if (record.stem.equals(STEM))
        {
            record.folder.delete();
        }

        return deleted;
    }

    /** Writes the camera of a saved recap next to its file, from a copy taken now. */
    public static boolean saveTrack(RecapRecord record, RecapTrack track)
    {
        if (record.folder == null || track == null)
        {
            return false;
        }

        RecapTrack copy = RecapTrack.tail(track, track.size());

        RecapWriter.write(side(record, ".track"), copy::write, null);

        return true;
    }

    /** The camera of a recap, or null when it has none: a recap made before the camera was kept. */
    public static RecapTrack loadTrack(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapTrack.read(waited(side(record, ".track")));
    }

    /** Writes how the recorded player moved, next to the recap, from a copy taken now. */
    public static boolean saveMotion(RecapRecord record, RecapMotion motion)
    {
        if (record.folder == null || motion == null)
        {
            return false;
        }

        RecapMotion copy = RecapMotion.tail(motion, motion.size());

        RecapWriter.write(side(record, ".motion"), copy::write, null);

        return true;
    }

    public static RecapMotion loadMotion(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapMotion.read(waited(side(record, ".motion")));
    }

    /** Writes what happened to the world's blocks during the recap, next to it, from a copy taken now. */
    public static boolean saveEvents(RecapRecord record, RecapEvents events)
    {
        if (record.folder == null || events == null)
        {
            return false;
        }

        RecapEvents copy = RecapEvents.copy(events);

        RecapWriter.write(side(record, ".world"), copy::write, null);

        return true;
    }

    public static RecapEvents loadEvents(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapEvents.read(waited(side(record, ".world")));
    }

    /** Writes the time of day and the weather of every tick, next to the recap, from a copy taken now. */
    public static boolean saveEnvironment(RecapRecord record, RecapEnvironment environment)
    {
        if (record.folder == null || environment == null)
        {
            return false;
        }

        RecapEnvironment copy = RecapEnvironment.tail(environment, environment.size());

        RecapWriter.write(side(record, ".env"), copy::write, null);

        return true;
    }

    public static RecapEnvironment loadEnvironment(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapEnvironment.read(waited(side(record, ".env")));
    }

    /** What the player had on it and its interface's numbers, from a copy taken now. */
    public static boolean saveGear(RecapRecord record, RecapGear gear)
    {
        if (record.folder == null || gear == null)
        {
            return false;
        }

        RecapGear copy = RecapGear.tail(gear, gear.size());

        RecapWriter.write(side(record, ".gear"), copy::write, null);

        return true;
    }

    public static RecapGear loadGear(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapGear.read(waited(side(record, ".gear")));
    }

    /** The other entities around, from a copy taken now. */
    public static boolean saveEntities(RecapRecord record, RecapEntities entities)
    {
        if (record.folder == null || entities == null)
        {
            return false;
        }

        RecapEntities copy = RecapEntities.tail(entities, 0);

        RecapWriter.write(side(record, ".mobs"), copy::write, null);

        return true;
    }

    public static RecapEntities loadEntities(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapEntities.read(waited(side(record, ".mobs")));
    }

    /** The world's sounds, from a copy taken now. */
    public static boolean saveSounds(RecapRecord record, RecapSounds sounds)
    {
        if (record.folder == null || sounds == null)
        {
            return false;
        }

        RecapSounds copy = RecapSounds.tail(sounds, 0);

        RecapWriter.write(side(record, ".sounds"), copy::write, null);

        return true;
    }

    public static RecapSounds loadSounds(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapSounds.read(waited(side(record, ".sounds")));
    }

    /** The world's particles, from a copy taken now. */
    public static boolean saveParticles(RecapRecord record, RecapParticles particles)
    {
        if (record.folder == null || particles == null)
        {
            return false;
        }

        RecapParticles copy = RecapParticles.tail(particles, 0);

        RecapWriter.write(side(record, ".particles"), copy::write, null);

        return true;
    }

    public static RecapParticles loadParticles(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapParticles.read(waited(side(record, ".particles")));
    }

    /** Recorded first-person HUD stream, from a copy taken now. */
    public static boolean saveHud(RecapRecord record, RecapHudStream hud)
    {
        if (record.folder == null || hud == null || hud.isEmpty())
        {
            return false;
        }

        RecapHudStream copy = RecapHudStream.tail(hud, 0);

        RecapWriter.write(side(record, ".hud"), copy::write, null);

        return true;
    }

    public static RecapHudStream loadHud(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapHudStream.read(waited(side(record, ".hud")));
    }

    /** Writes the recorded point of view, beside the other files. */
    public static void savePov(RecapRecord record, RecapPov pov)
    {
        if (record != null && record.folder != null && pov != null && !pov.isEmpty())
        {
            RecapWriter.write(side(record, ".pov"), pov::write, null);
        }
    }

    public static RecapPov loadPov(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapPov.read(waited(side(record, ".pov")));
    }

    /** Recorded local section baseline for cross-dimension stages. */
    public static boolean saveBaseline(RecapRecord record, RecapBaseline baseline)
    {
        if (record.folder == null || baseline == null || baseline.isEmpty())
        {
            return false;
        }

        RecapBaseline copy = new RecapBaseline();

        copy.append(baseline);
        RecapWriter.write(side(record, ".base"), copy::write, null);

        return true;
    }

    public static RecapBaseline loadBaseline(RecapRecord record)
    {
        return record == null || record.folder == null ? null : RecapBaseline.read(waited(side(record, ".base")));
    }

    /**
     * Writes an already-isolated {@link RecapData} instance directly on {@link RecapWriter} without
     * cloning its arrays on the game thread. Ownership of {@code data} transfers to the writer.
     */
    public static void writeAllDirect(RecapRecord record, RecapData data, Runnable afterDataWritten)
    {
        if (record == null || record.folder == null || data == null)
        {
            return;
        }

        if (data.track != null)
        {
            RecapWriter.write(side(record, ".track"), data.track::write, null);
        }

        if (data.motion != null)
        {
            RecapWriter.write(side(record, ".motion"), data.motion::write, null);
        }

        if (data.events != null)
        {
            RecapWriter.write(side(record, ".world"), data.events::write, null);
        }

        if (data.environment != null)
        {
            RecapWriter.write(side(record, ".env"), data.environment::write, null);
        }

        if (data.gear != null)
        {
            RecapWriter.write(side(record, ".gear"), data.gear::write, null);
        }

        if (data.entities != null)
        {
            RecapWriter.write(side(record, ".mobs"), data.entities::write, null);
        }

        if (data.sounds != null)
        {
            RecapWriter.write(side(record, ".sounds"), data.sounds::write, null);
        }

        if (data.particles != null)
        {
            RecapWriter.write(side(record, ".particles"), data.particles::write, null);
        }

        if (data.hud != null && !data.hud.isEmpty())
        {
            RecapWriter.write(side(record, ".hud"), data.hud::write, null);
        }

        if (data.baseline != null && !data.baseline.isEmpty())
        {
            RecapWriter.write(side(record, ".base"), data.baseline::write, null);
        }

        if (afterDataWritten != null)
        {
            RecapWriter.writeData(side(record, ".done"), () ->
            {
                afterDataWritten.run();

                return true;
            });
        }
    }

    public static void consolidateSessionAsync(RecapRecord record, File sessionDir, int sliceCount)
    {
        consolidateSessionSyncOrAsync(record, sessionDir, sliceCount, true);
    }

    /**
     * Streams {@code slice_0000.dat .. slice_(N-1).dat} from {@code sessionDir} on the background
     * data thread, merges them into final sidecar files, and removes {@code sessionDir} once safe.
     */
    public static void consolidateSessionSyncOrAsync(RecapRecord record, File sessionDir, int sliceCount, boolean async)
    {
        if (record == null || record.folder == null || sessionDir == null || sliceCount <= 0)
        {
            return;
        }

        RecapData[] box = new RecapData[1];
        boolean[] allOk = {true};

        RecapWriter.writeData(new File(sessionDir, ".merge"), () ->
        {
            box[0] = mergeSlices(sessionDir, sliceCount);

            return box[0] != null;
        });

        queueMergedWrite(side(record, ".track"), () -> box[0] != null && box[0].track != null ? box[0].track::write : null, allOk);
        queueMergedWrite(side(record, ".motion"), () -> box[0] != null && box[0].motion != null ? box[0].motion::write : null, allOk);
        queueMergedWrite(side(record, ".world"), () -> box[0] != null && box[0].events != null ? box[0].events::write : null, allOk);
        queueMergedWrite(side(record, ".env"), () -> box[0] != null && box[0].environment != null ? box[0].environment::write : null, allOk);
        queueMergedWrite(side(record, ".gear"), () -> box[0] != null && box[0].gear != null ? box[0].gear::write : null, allOk);
        queueMergedWrite(side(record, ".mobs"), () -> box[0] != null && box[0].entities != null ? box[0].entities::write : null, allOk);
        queueMergedWrite(side(record, ".sounds"), () -> box[0] != null && box[0].sounds != null ? box[0].sounds::write : null, allOk);
        queueMergedWrite(side(record, ".particles"), () -> box[0] != null && box[0].particles != null ? box[0].particles::write : null, allOk);
        queueMergedWrite(side(record, ".hud"), () -> box[0] != null && box[0].hasHud() ? box[0].hud::write : null, allOk);
        queueMergedWrite(side(record, ".base"), () -> box[0] != null && box[0].hasBaseline() ? box[0].baseline::write : null, allOk);

        File doneKey = new File(sessionDir, ".cleanup");

        RecapWriter.writeData(doneKey, () ->
        {
            if (box[0] != null && allOk[0])
            {
                RecapSpool.deleteDirectory(sessionDir);
            }

            box[0] = null;

            return allOk[0];
        });

        if (!async)
        {
            RecapWriter.await(doneKey);
        }
    }

    private static void queueMergedWrite(File target, java.util.function.Supplier<RecapWriter.Job> supplier, boolean[] allOk)
    {
        RecapWriter.write(target, (into) ->
        {
            RecapWriter.Job job = supplier.get();

            if (job == null)
            {
                return false;
            }

            boolean ok = job.write(into);

            if (!ok)
            {
                allOk[0] = false;
            }

            return ok;
        }, null);
    }

    private static RecapData mergeSlices(File sessionDir, int sliceCount)
    {
        RecapData merged = new RecapData();

        merged.track = new RecapTrack();
        merged.motion = new RecapMotion();
        merged.events = new RecapEvents();
        merged.environment = new RecapEnvironment();
        merged.gear = new RecapGear();
        merged.entities = new RecapEntities();
        merged.sounds = new RecapSounds();
        merged.particles = new RecapParticles();
        merged.hud = new RecapHudStream();
        merged.baseline = new RecapBaseline();

        int tickOffset = 0;
        int loaded = 0;

        for (int i = 0; i < sliceCount; i++)
        {
            RecapSpool.Slice slice = RecapSpool.Slice.read(RecapSpool.Session.sliceFile(sessionDir, i));

            if (slice == null)
            {
                continue;
            }

            merged.track.append(slice.track);
            merged.motion.append(slice.motion);
            merged.events.append(slice.events, tickOffset);
            merged.environment.append(slice.environment);
            merged.gear.append(slice.gear);
            merged.entities.append(slice.entities, tickOffset);
            merged.sounds.append(slice.sounds, tickOffset);
            merged.particles.append(slice.particles, tickOffset);
            merged.hud.append(slice.hud, tickOffset);
            merged.baseline.append(slice.baseline);
            tickOffset += slice.ticks;
            loaded += 1;
        }

        return loaded > 0 ? merged : null;
    }

    private static File waited(File file)
    {
        RecapWriter.await(file);

        return file;
    }

    private static File side(RecapRecord record, String extension)
    {
        return new File(record.folder, record.stem + extension);
    }

    private static File file(RecapRecord record)
    {
        return side(record, EXTENSION);
    }
}
