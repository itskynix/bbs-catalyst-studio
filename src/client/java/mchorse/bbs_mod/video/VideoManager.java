package mchorse.bbs_mod.video;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.resources.AssetProvider;
import mchorse.bbs_mod.resources.Link;

import java.io.File;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;

public class VideoManager
{
    private static final long STOP_MS = 5_000;

    private static final long DELETE_MS = 60_000;

    private static final long RETRY_MS = 3_000;

    private final Map<Link, VideoPlayer> players = new HashMap<>();

    private final Map<Object, PlayerEntry> ownedPlayers = new IdentityHashMap<>();

    private long frame;

    public VideoPlayer get(Link link)
    {
        if (!this.players.containsKey(link))
        {
            File file = BBSMod.getProvider().getFile(link);
            if (file == null || !file.isFile())
            {
                file = AssetProvider.resolveDirectFile(link);
            }
            VideoPlayer player = null;

            if (file != null && file.isFile())
            {
                player = new VideoPlayer(file);
            }

            this.players.put(link, player);

            return player;
        }

        return this.players.get(link);
    }

    public VideoPlayer getPlayer(Object owner, Link link)
    {
        PlayerEntry entry = this.ownedPlayers.get(owner);
        long now = System.currentTimeMillis();

        if (entry == null)
        {
            entry = this.adopt(owner, link);
        }

        boolean broken = entry != null && (entry.player == null || entry.player.isInvalid());
        boolean retry = broken && now - entry.createdAt > RETRY_MS;

        if (entry == null || !entry.link.equals(link) || retry)
        {
            if (entry != null && entry.player != null)
            {
                entry.player.delete();
            }

            File file = BBSMod.getProvider().getFile(link);
            if (file == null || !file.isFile())
            {
                file = AssetProvider.resolveDirectFile(link);
            }
            VideoPlayer player = file != null && file.isFile() ? new VideoPlayer(file) : null;

            entry = new PlayerEntry(link, player);
            this.ownedPlayers.put(owner, entry);
        }

        entry.lastUsed = now;
        entry.frame = this.frame;

        return entry.player;
    }

    private PlayerEntry adopt(Object owner, Link link)
    {
        Object taken = null;
        PlayerEntry adopted = null;

        for (Map.Entry<Object, PlayerEntry> pair : this.ownedPlayers.entrySet())
        {
            PlayerEntry entry = pair.getValue();

            if (entry.frame < this.frame && entry.link.equals(link) && entry.player != null && !entry.player.isInvalid())
            {
                taken = pair.getKey();
                adopted = entry;

                break;
            }
        }

        if (adopted != null)
        {
            this.ownedPlayers.remove(taken);
            this.ownedPlayers.put(owner, adopted);
        }

        return adopted;
    }

    public VideoPlayer peekPlayer(Object owner)
    {
        PlayerEntry entry = this.ownedPlayers.get(owner);

        return entry == null ? null : entry.player;
    }

    public void release(Object owner)
    {
        PlayerEntry entry = this.ownedPlayers.remove(owner);

        if (entry != null && entry.player != null)
        {
            entry.player.delete();
        }
    }

    public void startFrame()
    {
        this.frame += 1;
    }

    public void update()
    {
        if (this.ownedPlayers.isEmpty())
        {
            return;
        }

        long now = System.currentTimeMillis();
        Iterator<PlayerEntry> it = this.ownedPlayers.values().iterator();

        while (it.hasNext())
        {
            PlayerEntry entry = it.next();

            if (now - entry.lastUsed > DELETE_MS)
            {
                if (entry.player != null)
                {
                    entry.player.delete();
                }

                it.remove();
            }
            else if (entry.player != null && now - entry.lastUsed > STOP_MS)
            {
                entry.player.stop();
            }
        }
    }

    public void delete()
    {
        net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
        if (mc != null && !mc.isOnThread())
        {
            mc.execute(this::delete);
            return;
        }

        for (VideoPlayer player : this.players.values())
        {
            if (player != null)
            {
                player.delete();
            }
        }

        this.players.clear();

        for (PlayerEntry entry : this.ownedPlayers.values())
        {
            if (entry.player != null)
            {
                entry.player.delete();
            }
        }

        this.ownedPlayers.clear();
    }

    private static class PlayerEntry
    {
        public final Link link;
        public final VideoPlayer player;
        public final long createdAt = System.currentTimeMillis();
        public long lastUsed;
        public long frame = -1;

        public PlayerEntry(Link link, VideoPlayer player)
        {
            this.link = link;
            this.player = player;
        }
    }
}
