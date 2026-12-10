package mchorse.bbs_mod.network;

import net.minecraft.client.MinecraftClient;
import net.minecraft.network.PacketByteBuf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class PresenceClient
{
    public static final byte WATCHING = 0;
    public static final byte VIEWING = 1;
    public static final byte EDITING = 2;
    public static final byte RECORDING = 3;

    public static final long CURSOR_LIFE = 2500L;

    public static class Peer
    {
        public UUID id;
        public String name = "";
        public String film = "";
        public byte kind;
        public String section = "";
        public int color;
        public boolean cursor;
        public String area = "";
        public float tick;
        public float row;
        public long cursorSeen;
    }

    private static final Map<UUID, Peer> peers = new LinkedHashMap<>();

    private static String hoverArea = "";
    private static float hoverTick;
    private static float hoverRow;
    private static long hoverAt;

    public static void reset()
    {
        peers.clear();
        hoverArea = "";
        hoverAt = 0L;
    }

    public static void receive(PacketByteBuf buf)
    {
        UUID id = buf.readUuid();
        String name = buf.readString();
        String film = buf.readString();
        byte kind = buf.readByte();
        String section = buf.readString();
        int color = buf.readInt();
        boolean cursor = buf.readBoolean();
        String area = cursor ? buf.readString() : "";
        float tick = cursor ? buf.readFloat() : 0F;
        float row = cursor ? buf.readFloat() : 0F;

        MinecraftClient client = MinecraftClient.getInstance();

        client.execute(() ->
        {
            if (client.player != null && client.player.getUuid().equals(id))
            {
                return;
            }

            if (kind < 0)
            {
                peers.remove(id);

                return;
            }

            Peer peer = peers.computeIfAbsent(id, (uuid) -> new Peer());

            peer.id = id;
            peer.name = name;
            peer.film = film;
            peer.kind = kind;
            peer.section = section;
            peer.color = color;
            peer.cursor = cursor;

            if (cursor)
            {
                peer.area = area;
                peer.tick = tick;
                peer.row = row;
                peer.cursorSeen = System.currentTimeMillis();
            }
        });
    }

    public static List<Peer> on(String film)
    {
        List<Peer> list = new ArrayList<>();

        for (Peer peer : peers.values())
        {
            if (peer.film.equals(film))
            {
                list.add(peer);
            }
        }

        return list;
    }

    public static List<Peer> in(String film, String section)
    {
        List<Peer> list = new ArrayList<>();

        for (Peer peer : peers.values())
        {
            if (peer.film.equals(film) && peer.section.equals(section) && peer.kind > WATCHING)
            {
                list.add(peer);
            }
        }

        return list;
    }

    public static List<Peer> cursors(String film, String area)
    {
        List<Peer> list = new ArrayList<>();
        long now = System.currentTimeMillis();

        for (Peer peer : peers.values())
        {
            if (peer.cursor && peer.film.equals(film) && peer.area.equals(area) && now - peer.cursorSeen < CURSOR_LIFE)
            {
                list.add(peer);
            }
        }

        return list;
    }

    public static void hover(String area, float tick, float row)
    {
        hoverArea = area;
        hoverTick = tick;
        hoverRow = row;
        hoverAt = System.currentTimeMillis();
    }

    public static boolean isHovering(long now)
    {
        return now - hoverAt < 250L && !hoverArea.isEmpty();
    }

    public static long hoverTime()
    {
        return hoverAt;
    }

    public static String hoverArea()
    {
        return hoverArea;
    }

    public static float hoverTick()
    {
        return hoverTick;
    }

    public static float hoverRow()
    {
        return hoverRow;
    }
}
