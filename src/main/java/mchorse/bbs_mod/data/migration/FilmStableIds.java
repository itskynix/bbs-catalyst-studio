package mchorse.bbs_mod.data.migration;

import com.mojang.logging.LogUtils;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.StableIds;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Set;

public class FilmStableIds implements IDataMigration
{
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String ANCHOR_CHANNEL_TYPE = "anchor";

    @Override
    public int getVersion()
    {
        return 1;
    }

    @Override
    public void migrate(MapType data)
    {
        ListType replays = data.has("replays") ? data.getList("replays") : new ListType();

        List<String> replayIds = stampReplayIds(replays);
        List<Map<String, String>> formMappings = new ArrayList<>();

        for (BaseType replayType : replays)
        {
            MapType replay = replayType.isMap() ? replayType.asMap() : null;

            formMappings.add(replay == null ? Map.of() : FormStableIds.ensureReplay(replay));
        }

        for (int i = 0; i < replays.size(); i++)
        {
            if (!replays.get(i).isMap())
            {
                continue;
            }

            MapType replay = replays.get(i).asMap();

            if (replay.has("properties"))
            {
                convertAnchorChannels(replay.getMap("properties"), replayIds, formMappings);
            }

            if (replay.has("form"))
            {
                convertFormAnchors(replay.getMap("form"), replayIds, formMappings);
            }
        }

        if (data.has("camera"))
        {
            convertCameraSelectors(data.getList("camera"), replayIds, formMappings);
        }
    }

    private static List<String> stampReplayIds(ListType replays)
    {
        List<String> taken = new ArrayList<>();

        for (BaseType type : replays)
        {
            if (type.isMap() && StableIds.isStableId(type.asMap().getString(StableIds.KEY)))
            {
                taken.add(type.asMap().getString(StableIds.KEY));
            }
        }

        List<String> ids = new ArrayList<>();
        Set<String> assigned = new HashSet<>();

        for (BaseType type : replays)
        {
            if (!type.isMap())
            {
                ids.add(null);

                continue;
            }

            MapType replay = type.asMap();
            String id = replay.getString(StableIds.KEY);

            if (!StableIds.isStableId(id) || assigned.contains(id))
            {
                id = StableIds.fromLegacyIndex(ids.size(), taken);

                taken.add(id);
                replay.putString(StableIds.KEY, id);
            }

            assigned.add(id);
            ids.add(id);
        }

        return ids;
    }

    private static void convertFormAnchors(MapType form, List<String> replayIds, List<Map<String, String>> formMappings)
    {
        if (form.has("anchor"))
        {
            convertAnchor(form.getMap("anchor"), replayIds, formMappings);
        }

        for (BaseType stateType : form.has("states") ? form.getList("states") : new ListType())
        {
            if (stateType.isMap() && stateType.asMap().has("properties"))
            {
                convertAnchorChannels(stateType.asMap().getMap("properties"), replayIds, formMappings);
            }
        }

        for (BaseType partType : FormStableIds.getParts(form))
        {
            if (partType.isMap() && partType.asMap().has("form"))
            {
                convertFormAnchors(partType.asMap().getMap("form"), replayIds, formMappings);
            }
        }
    }

    private static void convertAnchorChannels(MapType properties, List<String> replayIds, List<Map<String, String>> formMappings)
    {
        for (MapType channel : channelsOf(properties))
        {
            if (!channel.getString("type").equals(ANCHOR_CHANNEL_TYPE))
            {
                continue;
            }

            for (BaseType keyframe : channel.getList("keyframes"))
            {
                if (keyframe.isMap() && keyframe.asMap().has("value") && keyframe.asMap().get("value").isMap())
                {
                    convertAnchor(keyframe.asMap().getMap("value"), replayIds, formMappings);
                }
            }
        }
    }

    private static List<MapType> channelsOf(MapType properties)
    {
        List<MapType> channels = new ArrayList<>();

        if (FormStableIds.isTrackList(properties))
        {
            for (BaseType entryType : properties.getList(FormStableIds.TRACKS))
            {
                if (entryType.isMap() && entryType.asMap().has("channel") && entryType.asMap().get("channel").isMap())
                {
                    channels.add(entryType.asMap().getMap("channel"));
                }
            }
        }
        else
        {
            for (String key : properties.keys())
            {
                BaseType channelType = properties.get(key);

                if (channelType.isMap())
                {
                    channels.add(channelType.asMap());
                }
            }
        }

        return channels;
    }

    private static void convertAnchor(MapType anchor, List<String> replayIds, List<Map<String, String>> formMappings)
    {
        BaseType actor = anchor.get("actor");

        if (actor == null)
        {
            return;
        }

        boolean converted = BaseType.isString(actor);
        int index = converted ? replayIds.indexOf(anchor.getString("actor")) : anchor.getInt("actor", -1);
        String id = index >= 0 && index < replayIds.size() ? replayIds.get(index) : null;

        if (index >= 0 && id == null)
        {
            LOGGER.warn("Anchor points at replay [" + index + "] which does not exist; unanchoring");
        }

        if (!converted)
        {
            anchor.putString("actor", id == null ? "" : id);
        }

        if (id != null && anchor.has("attachment"))
        {
            anchor.putString("attachment", rewriteAttachment(anchor.getString("attachment"), formMappings.get(index)));
        }
    }

    private static void convertCameraSelectors(ListType camera, List<String> replayIds, List<Map<String, String>> formMappings)
    {
        for (BaseType clipType : camera)
        {
            if (!clipType.isMap())
            {
                continue;
            }

            MapType clip = clipType.asMap();
            BaseType selector = clip.get("selector");

            if (selector == null)
            {
                continue;
            }

            boolean converted = BaseType.isString(selector);
            int index = converted ? replayIds.indexOf(clip.getString("selector")) : clip.getInt("selector", -1);
            String id = index >= 0 && index < replayIds.size() ? replayIds.get(index) : null;

            if (index >= 0 && id == null)
            {
                LOGGER.warn("Camera clip selector points at replay [" + index + "] which does not exist; clearing");
            }

            if (!converted)
            {
                clip.putString("selector", id == null ? "" : id);
            }

            if (id != null && clip.has("group"))
            {
                clip.putString("group", rewriteAttachment(clip.getString("group"), formMappings.get(index)));
            }
        }
    }

    private static String rewriteAttachment(String attachment, Map<String, String> mapping)
    {
        return attachment.isEmpty() ? attachment : FormStableIds.rewriteTrackKey(attachment, mapping);
    }
}
