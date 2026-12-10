package mchorse.bbs_mod.network;

import mchorse.bbs_mod.utils.PlayerColor;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class Presence
{
    public static final byte GONE = -1;

    private static final int MAX_TEXT = 128;
    private static final long MIN_INTERVAL = 40L;

    private static class Entry
    {
        public String name;
        public String film;
        public byte kind;
        public String section;
        public boolean cursor;
        public String area;
        public float tick;
        public float row;
        public long received;
    }

    private static final Map<UUID, Entry> entries = new HashMap<>();

    public static void reset()
    {
        entries.clear();
    }

    public static void changeFilm(MinecraftServer server, ServerPlayerEntity player, String film)
    {
        String old = EditSessions.viewingFilm(player.getUuid());

        EditSessions.setViewing(player, film);

        if (old.equals(film))
        {
            return;
        }

        entries.remove(player.getUuid());

        if (!old.isEmpty())
        {
            relay(server, player.getUuid(), player.getGameProfile().getName(), old, GONE, "", false, "", 0F, 0F, player.getUuid());
        }

        if (film.isEmpty())
        {
            return;
        }

        for (Map.Entry<UUID, Entry> other : entries.entrySet())
        {
            Entry entry = other.getValue();

            if (entry.film.equals(film))
            {
                BBSNetworking.send(player, ServerNetwork.CLIENT_PRESENCE, write(other.getKey(), entry.name, entry.film, entry.kind, entry.section, entry.cursor, entry.area, entry.tick, entry.row));
            }
        }
    }

    public static void left(MinecraftServer server, ServerPlayerEntity player)
    {
        Entry entry = entries.remove(player.getUuid());
        String film = EditSessions.viewingFilm(player.getUuid());

        if (entry != null && !film.isEmpty())
        {
            relay(server, player.getUuid(), player.getGameProfile().getName(), film, GONE, "", false, "", 0F, 0F, player.getUuid());
        }
    }

    public static void receive(MinecraftServer server, ServerPlayerEntity player, PacketByteBuf buf)
    {
        String film = buf.readString(MAX_TEXT);
        byte kind = buf.readByte();
        String section = buf.readString(MAX_TEXT);
        boolean cursor = buf.readBoolean();
        String area = cursor ? buf.readString(MAX_TEXT) : "";
        float tick = cursor ? buf.readFloat() : 0F;
        float row = cursor ? buf.readFloat() : 0F;

        server.execute(() ->
        {
            if (film.isEmpty() || kind < 0 || !Float.isFinite(tick) || !Float.isFinite(row) || !film.equals(EditSessions.viewingFilm(player.getUuid())))
            {
                return;
            }

            long now = System.currentTimeMillis();
            Entry entry = entries.computeIfAbsent(player.getUuid(), (uuid) -> new Entry());

            if (now - entry.received < MIN_INTERVAL)
            {
                return;
            }

            entry.name = player.getGameProfile().getName();
            entry.film = film;
            entry.kind = kind;
            entry.section = section;
            entry.cursor = cursor;
            entry.area = area;
            entry.tick = tick;
            entry.row = row;
            entry.received = now;

            relay(server, player.getUuid(), entry.name, film, kind, section, cursor, area, tick, row, player.getUuid());
        });
    }

    private static void relay(MinecraftServer server, UUID who, String name, String film, byte kind, String section, boolean cursor, String area, float tick, float row, UUID except)
    {
        for (UUID viewer : EditSessions.viewers(film))
        {
            ServerPlayerEntity other = viewer.equals(except) ? null : server.getPlayerManager().getPlayer(viewer);

            if (other != null)
            {
                BBSNetworking.send(other, ServerNetwork.CLIENT_PRESENCE, write(who, name, film, kind, section, cursor, area, tick, row));
            }
        }
    }

    private static PacketByteBuf write(UUID who, String name, String film, byte kind, String section, boolean cursor, String area, float tick, float row)
    {
        PacketByteBuf buf = PacketByteBufs.create();

        buf.writeUuid(who);
        buf.writeString(name);
        buf.writeString(film);
        buf.writeByte(kind);
        buf.writeString(section);
        buf.writeInt(PlayerColor.locatorBar(who));
        buf.writeBoolean(cursor);

        if (cursor)
        {
            buf.writeString(area);
            buf.writeFloat(tick);
            buf.writeFloat(row);
        }

        return buf;
    }
}
