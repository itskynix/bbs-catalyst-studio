package mchorse.bbs_mod.network;

import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class EditSessions
{
    public static final long LOCK_TIMEOUT = 5L * 60L * 1000L;

    public static final byte KIND_FILM = 0;
    public static final byte KIND_EDITING = 1;
    public static final byte KIND_RECORDING = 2;

    private static final Map<UUID, UUID> sessions = new HashMap<>();
    private static final Map<String, Lock> locks = new HashMap<>();
    private static final Map<UUID, Lock> editing = new HashMap<>();
    private static final Map<String, Lock> recording = new HashMap<>();
    private static final Map<UUID, Lock> viewing = new HashMap<>();

    public static class Lock
    {
        public final UUID player;
        public final UUID session;
        public final String playerName;
        public final byte kind;
        public final String film;
        public final int replay;
        public long touched;

        public Lock(UUID player, UUID session, String playerName, byte kind, String film, int replay)
        {
            this.player = player;
            this.session = session;
            this.playerName = playerName;
            this.kind = kind;
            this.film = film;
            this.replay = replay;
            this.touched = System.currentTimeMillis();
        }

        public boolean isExpired(long now)
        {
            return this.kind == KIND_FILM && now - this.touched > LOCK_TIMEOUT;
        }

        public void write(PacketByteBuf buf)
        {
            buf.writeByte(this.kind);
            buf.writeString(this.film);
            buf.writeInt(this.replay);
            buf.writeUuid(this.player);
            buf.writeString(this.playerName);
        }
    }

    public static boolean isShared(MinecraftServer server)
    {
        return server != null && (server.isDedicated() || server.isRemote());
    }

    public static UUID start(ServerPlayerEntity player)
    {
        UUID session = UUID.randomUUID();

        sessions.put(player.getUuid(), session);

        return session;
    }

    public static void end(UUID player)
    {
        UUID session = sessions.remove(player);

        locks.values().removeIf((lock) -> lock.player.equals(player) && (session == null || lock.session.equals(session)));
        recording.values().removeIf((lock) -> lock.player.equals(player));
        editing.remove(player);
        viewing.remove(player);
    }

    public static UUID session(ServerPlayerEntity player)
    {
        UUID session = sessions.get(player.getUuid());

        return session == null ? start(player) : session;
    }

    private static Lock lock(ServerPlayerEntity player, byte kind, String film, int replay)
    {
        return new Lock(player.getUuid(), session(player), player.getGameProfile().getName(), kind, film, replay);
    }

    public static Lock acquire(String key, ServerPlayerEntity player)
    {
        Lock held = holder(key);
        UUID session = session(player);

        if (held != null && !held.session.equals(session))
        {
            return held;
        }

        if (held == null)
        {
            locks.put(key, lock(player, KIND_FILM, key.startsWith("film:") ? key.substring(5) : key, -1));
        }
        else
        {
            held.touched = System.currentTimeMillis();
        }

        return null;
    }

    public static boolean canWrite(String key, ServerPlayerEntity player)
    {
        return acquire(key, player) == null;
    }

    public static void release(String key, ServerPlayerEntity player)
    {
        Lock held = locks.get(key);

        if (held != null && held.session.equals(sessions.get(player.getUuid())))
        {
            locks.remove(key);
        }
    }

    public static Lock holder(String key)
    {
        Lock held = locks.get(key);

        if (held != null && held.isExpired(System.currentTimeMillis()))
        {
            locks.remove(key);

            return null;
        }

        return held;
    }

    public static void move(String from, String to)
    {
        Lock held = locks.remove(from);

        if (held != null)
        {
            Lock moved = new Lock(held.player, held.session, held.playerName, held.kind, to.startsWith("film:") ? to.substring(5) : to, held.replay);

            locks.put(to, moved);
        }
    }

    public static void purge()
    {
        long now = System.currentTimeMillis();
        Iterator<Lock> iterator = locks.values().iterator();

        while (iterator.hasNext())
        {
            if (iterator.next().isExpired(now))
            {
                iterator.remove();
            }
        }
    }

    public static String film(String id)
    {
        return "film:" + id;
    }

    public static String replay(String film, int replay)
    {
        return film + "/" + replay;
    }

    public static void setEditing(ServerPlayerEntity player, String film, int replay)
    {
        UUID session = session(player);

        locks.values().removeIf((lock) -> lock.session.equals(session) && !lock.film.equals(film));

        if (film.isEmpty() || replay < 0)
        {
            editing.remove(player.getUuid());
        }
        else
        {
            editing.put(player.getUuid(), lock(player, KIND_EDITING, film, replay));
        }
    }

    public static void setViewing(ServerPlayerEntity player, String film)
    {
        if (film.isEmpty())
        {
            viewing.remove(player.getUuid());
        }
        else
        {
            viewing.put(player.getUuid(), lock(player, KIND_EDITING, film, -1));
        }
    }

    public static Lock viewer(String film, UUID except)
    {
        for (Lock lock : viewing.values())
        {
            if (lock.film.equals(film) && !lock.player.equals(except))
            {
                return lock;
            }
        }

        return null;
    }

    public static String viewingFilm(UUID player)
    {
        Lock lock = viewing.get(player);

        return lock == null ? "" : lock.film;
    }

    public static List<UUID> viewers(String film)
    {
        List<UUID> viewers = new ArrayList<>();

        for (Lock lock : viewing.values())
        {
            if (lock.film.equals(film))
            {
                viewers.add(lock.player);
            }
        }

        return viewers;
    }

    public static UUID recordingHolder(String film, int replay)
    {
        Lock held = recording.get(replay(film, replay));

        return held == null ? null : held.player;
    }

    public static Lock startRecording(ServerPlayerEntity player, String film, int replay)
    {
        String key = replay(film, replay);
        Lock held = recording.get(key);

        if (held != null && !held.player.equals(player.getUuid()))
        {
            return held;
        }

        for (Lock lock : editing.values())
        {
            if (!lock.player.equals(player.getUuid()) && lock.film.equals(film) && lock.replay == replay)
            {
                return lock;
            }
        }

        recording.put(key, lock(player, KIND_RECORDING, film, replay));

        return null;
    }

    public static Lock recordedByOther(ServerPlayerEntity player, String film, int replay)
    {
        for (Lock lock : recording.values())
        {
            if (!lock.player.equals(player.getUuid()) && lock.film.equals(film) && (replay < 0 || lock.replay == replay))
            {
                return lock;
            }
        }

        return null;
    }

    public static boolean stopRecording(ServerPlayerEntity player)
    {
        return recording.values().removeIf((lock) -> lock.player.equals(player.getUuid()));
    }

    public static void write(PacketByteBuf buf)
    {
        purge();

        List<Lock> all = new ArrayList<>(locks.values());

        all.addAll(editing.values());
        all.addAll(recording.values());

        buf.writeInt(all.size());

        for (Lock lock : all)
        {
            lock.write(buf);
        }
    }
}
