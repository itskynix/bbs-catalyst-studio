package mchorse.bbs_mod.network;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.film.Film;
import mchorse.bbs_mod.film.sync.FilmHub;
import mchorse.bbs_mod.film.sync.FilmSections;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FilmSync
{
    private static final FilmHub HUB = new FilmHub(new FilmHub.Store()
    {
        @Override
        public MapType load(String film)
        {
            Film loaded = BBSMod.getFilms().load(film);

            return loaded == null ? null : loaded.toData().asMap();
        }

        @Override
        public boolean save(String film, MapType data)
        {
            return BBSMod.getFilms().save(film, data);
        }
    });

    public static FilmHub hub()
    {
        return HUB;
    }

    public static void reset()
    {
        HUB.forgetAll();
    }

    private static UUID recordingHolder(String film, String section)
    {
        if (!FilmSections.isReplay(section))
        {
            return null;
        }

        int index = HUB.replayIndex(film, FilmSections.replayId(section));

        return index < 0 ? null : EditSessions.recordingHolder(film, index);
    }

    public static List<FilmHub.Patch> decode(BaseType data)
    {
        List<FilmHub.Patch> patches = new ArrayList<>();

        if (data == null || !data.isList())
        {
            return patches;
        }

        for (BaseType entry : data.asList())
        {
            if (!entry.isMap())
            {
                continue;
            }

            MapType map = entry.asMap();
            String section = map.getString("section");

            if (section.isEmpty())
            {
                continue;
            }

            patches.add(new FilmHub.Patch(section, map.getInt("base"), map.has("data") ? map.get("data") : null));
        }

        return patches;
    }

    public static void apply(MinecraftServer server, ServerPlayerEntity player, String film, List<FilmHub.Patch> patches)
    {
        List<FilmHub.Result> results = HUB.apply(film, player.getUuid(), patches, System.currentTimeMillis(), FilmSync::recordingHolder);
        StringBuilder summary = new StringBuilder();

        for (FilmHub.Result result : results)
        {
            summary.append(result.section).append("=").append(result.status).append("@").append(result.rev).append(" ");
        }

        BBSMod.LOGGER.info("[BBS sync] server " + player.getGameProfile().getName() + " " + film + " patches=" + patches.size() + " results=" + summary + " viewers=" + EditSessions.viewers(film).size());

        if (results.isEmpty())
        {
            return;
        }

        ListType replies = new ListType();
        ListType shared = new ListType();
        boolean locked = false;

        for (FilmHub.Result result : results)
        {
            MapType reply = new MapType();

            reply.putString("section", result.section);
            reply.putInt("status", result.status.ordinal());
            reply.putInt("rev", result.rev);

            if (result.data != null)
            {
                reply.put("data", result.data.copy());
            }

            if (result.holder != null)
            {
                reply.putString("holder", nameOf(server, result.holder));
                locked = true;
            }

            replies.add(reply);

            if (result.status == FilmHub.Status.OK)
            {
                MapType section = new MapType();

                section.putString("section", result.section);
                section.putInt("rev", result.rev);

                if (result.data != null)
                {
                    section.put("data", result.data.copy());
                }

                shared.add(section);
            }
        }

        MapType answer = new MapType();

        answer.putString("film", film);
        answer.put("results", replies);

        ServerNetwork.sendCrushed(player, ServerNetwork.CLIENT_FILM_PATCH_RESULT, answer);

        if (locked)
        {
            ServerNetwork.tell(player, "bbs.multiplayer.section_busy");
        }

        if (shared.size() == 0)
        {
            return;
        }

        MapType broadcast = new MapType();

        broadcast.putString("film", film);
        broadcast.putString("by", player.getGameProfile().getName());
        broadcast.put("sections", shared);

        for (UUID viewer : EditSessions.viewers(film))
        {
            ServerPlayerEntity other = server.getPlayerManager().getPlayer(viewer);

            if (other != null && other != player)
            {
                ServerNetwork.sendCrushed(other, ServerNetwork.CLIENT_FILM_PATCH, broadcast);
            }
        }
    }

    public static void sendRevisions(ServerPlayerEntity player, String film)
    {
        MapType revs = new MapType();

        for (Map.Entry<String, Integer> entry : HUB.revisions(film).entrySet())
        {
            revs.putInt(entry.getKey(), entry.getValue());
        }

        MapType data = new MapType();

        data.putString("film", film);
        data.put("revs", revs);

        ServerNetwork.sendCrushed(player, ServerNetwork.CLIENT_FILM_REVISIONS, data);
    }

    private static String nameOf(MinecraftServer server, UUID uuid)
    {
        ServerPlayerEntity player = server.getPlayerManager().getPlayer(uuid);

        return player == null ? "" : player.getGameProfile().getName();
    }
}
