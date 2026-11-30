package mchorse.bbs_mod.network;

import mchorse.bbs_mod.l10n.L10n;
import mchorse.bbs_mod.ui.framework.UIBaseMenu;
import mchorse.bbs_mod.ui.framework.UIScreen;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIMessageOverlayPanel;
import mchorse.bbs_mod.ui.framework.elements.overlay.UIOverlay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.PacketByteBuf;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public class StudioLocks
{
    public static final byte KIND_FILM = 0;
    public static final byte KIND_EDITING = 1;
    public static final byte KIND_RECORDING = 2;

    private static List<Entry> entries = Collections.emptyList();
    private static boolean canWrite = true;

    private static String sentFilm = "";
    private static int sentReplay = -1;

    private static String lastNotice;
    private static long lastNoticeTime;
    private static final long NOTICE_INTERVAL = 4000L;

    public static class Entry
    {
        public final byte kind;
        public final String film;
        public final int replay;
        public final UUID player;
        public final String playerName;

        public Entry(byte kind, String film, int replay, UUID player, String playerName)
        {
            this.kind = kind;
            this.film = film;
            this.replay = replay;
            this.player = player;
            this.playerName = playerName;
        }
    }

    public static boolean isShared()
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return !mc.isInSingleplayer() || (mc.getServer() != null && mc.getServer().isRemote());
    }

    public static void read(PacketByteBuf buf)
    {
        canWrite = buf.readBoolean();

        int count = buf.readInt();
        List<Entry> list = new ArrayList<>(count);

        for (int i = 0; i < count; i++)
        {
            byte kind = buf.readByte();
            String film = buf.readString();
            int replay = buf.readInt();
            UUID player = buf.readUuid();
            String name = buf.readString();

            list.add(new Entry(kind, film, replay, player, name));
        }

        entries = list;
    }

    public static void reset()
    {
        entries = Collections.emptyList();
        canWrite = true;
        sentFilm = "";
        sentReplay = -1;
    }

    private static boolean isOther(Entry entry)
    {
        MinecraftClient mc = MinecraftClient.getInstance();

        return mc.player == null || !entry.player.equals(mc.player.getUuid());
    }

    private static Entry find(byte kind, String film, int replay)
    {
        if (film == null)
        {
            return null;
        }

        for (Entry entry : entries)
        {
            if (entry.kind == kind && entry.film.equals(film) && (kind == KIND_FILM || entry.replay == replay) && isOther(entry))
            {
                return entry;
            }
        }

        return null;
    }

    public static boolean canWrite()
    {
        return canWrite;
    }

    public static Entry filmHolder(String film)
    {
        return find(KIND_FILM, film, -1);
    }

    public static Entry recordingOf(String film, int replay)
    {
        return find(KIND_RECORDING, film, replay);
    }

    public static Entry busy(String film, int replay)
    {
        Entry entry = recordingOf(film, replay);

        return entry == null ? find(KIND_EDITING, film, replay) : entry;
    }

    public static void sendEditing(String film, int replay)
    {
        film = film == null ? "" : film;

        if (!isShared() || !ClientNetwork.isIsBBSModOnServer() || (Objects.equals(film, sentFilm) && replay == sentReplay))
        {
            return;
        }

        sentFilm = film;
        sentReplay = replay;
        ClientNetwork.sendReplayEditing(film, replay);
    }

    public static void notifyBusy(Entry entry)
    {
        long now = System.currentTimeMillis();
        String said = entry.film + "/" + entry.replay + "/" + entry.player;

        if (said.equals(lastNotice) && now - lastNoticeTime < NOTICE_INTERVAL)
        {
            return;
        }

        lastNotice = said;
        lastNoticeTime = now;

        MinecraftClient mc = MinecraftClient.getInstance();
        Text text = Text.literal(L10n.lang("bbs.multiplayer.replay_busy").format(entry.playerName).get());

        if (mc.player != null)
        {
            mc.player.sendMessage(text, false);
        }

        UIBaseMenu menu = UIScreen.getCurrentMenu();

        if (menu != null)
        {
            UIOverlay.addOverlay(menu.context, new UIMessageOverlayPanel(L10n.lang("bbs.multiplayer.busy_title"), L10n.lang("bbs.multiplayer.replay_busy").format(entry.playerName)));
        }
    }
}
