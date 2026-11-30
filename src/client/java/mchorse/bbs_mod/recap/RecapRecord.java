package mchorse.bbs_mod.recap;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecapRecord
{
    public String id = "";
    java.io.File folder;
    String stem = "recap";
    public String name = "";
    public String worldKey = "";
    public String worldName = "";
    public String worldTarget = "";
    public boolean singleplayer = true;
    public int ticks;
    public long created;
    public boolean instant;
    public final RecapDimensions dimensions = new RecapDimensions();
    public final List<Integer> markers = new ArrayList<>();
    public final java.util.Map<Integer, String> markerNames = new java.util.TreeMap<>();
    private MapType view = new MapType();
    public final java.util.Map<String, RecapLook> looks = new java.util.TreeMap<>();
    public final java.util.Set<String> hiddenTypes = new java.util.TreeSet<>();
    public final java.util.Set<String> hiddenParticles = new java.util.TreeSet<>();
    public boolean hideSpectators;
    public String listener = "";
    public int inPoint;
    public int outPoint;
    public final mchorse.bbs_mod.utils.clips.Clips clips = RecapClips.create();

    public boolean isOn(RecapOption option)
    {
        return this.view.getBool(option.id, option.onByDefault());
    }

    public void setOn(RecapOption option, boolean on)
    {
        this.view.putBool(option.id, on);
    }

    public int getValue(RecapOption option)
    {
        int value = this.view.getInt(option.id + "_value", option.fallback);

        return Math.max(option.min, Math.min(option.max, value));
    }

    public void setValue(RecapOption option, int value)
    {
        this.view.putInt(option.id + "_value", Math.max(option.min, Math.min(option.max, value)));
    }

    public void addMarker(int tick)
    {
        int at = Math.max(0, Math.min(this.ticks, tick));

        if (!this.markers.contains(at))
        {
            this.markers.add(at);
            Collections.sort(this.markers);
        }
    }

    public void setEditable(RecapRecord other)
    {
        this.name = other.name;
        this.markers.clear();
        this.markers.addAll(other.markers);
        this.markerNames.clear();
        this.markerNames.putAll(other.markerNames);
        this.view = (MapType) other.view.copy();
        this.clips.fromData(other.clips.toData());
        this.looks.clear();

        for (java.util.Map.Entry<String, RecapLook> look : other.looks.entrySet())
        {
            this.looks.put(look.getKey(), RecapLook.fromData(look.getValue().toData()));
        }

        this.hiddenTypes.clear();
        this.hiddenTypes.addAll(other.hiddenTypes);
        this.hiddenParticles.clear();
        this.hiddenParticles.addAll(other.hiddenParticles);
        this.hideSpectators = other.hideSpectators;
        this.listener = other.listener;
        this.inPoint = other.inPoint;
        this.outPoint = other.outPoint;
    }

    private java.util.Map<String, RecapLook> dressed()
    {
        java.util.Map<String, RecapLook> dressed = new java.util.TreeMap<>(this.looks);

        dressed.values().removeIf(RecapLook::isPlain);

        return dressed;
    }

    public boolean sameEditable(RecapRecord other)
    {
        return this.name.equals(other.name) && this.markers.equals(other.markers) && this.markerNames.equals(other.markerNames) && this.view.equals(other.view) && this.dressed().equals(other.dressed())
            && this.hiddenTypes.equals(other.hiddenTypes) && this.hiddenParticles.equals(other.hiddenParticles) && this.hideSpectators == other.hideSpectators
            && this.listener.equals(other.listener) && this.inPoint == other.inPoint && this.outPoint == other.outPoint && this.clips.toData().equals(other.clips.toData());
    }

    private static void writeIds(MapType data, String key, java.util.Set<String> ids)
    {
        ListType list = new ListType();

        for (String id : ids)
        {
            list.addString(id);
        }

        data.put(key, list);
    }

    private static void readIds(MapType data, String key, java.util.Set<String> ids)
    {
        for (BaseType id : data.getList(key))
        {
            if (id.isString())
            {
                ids.add(id.asString());
            }
        }
    }

    public MapType toData()
    {
        MapType data = new MapType();
        ListType markers = new ListType();

        for (int marker : this.markers)
        {
            markers.addInt(marker);
        }

        data.putString("name", this.name);
        data.putString("world_key", this.worldKey);
        data.putString("world_name", this.worldName);
        data.putString("world_target", this.worldTarget);
        data.putBool("singleplayer", this.singleplayer);
        data.putInt("ticks", this.ticks);
        data.putLong("created", this.created);
        data.putBool("instant", this.instant);

        if (!this.dimensions.isEmpty())
        {
            data.put("dimensions", this.dimensions.toData());
        }

        data.put("markers", markers);

        MapType names = new MapType();

        for (java.util.Map.Entry<Integer, String> name : this.markerNames.entrySet())
        {
            names.putString(String.valueOf(name.getKey()), name.getValue());
        }

        data.put("marker_names", names);
        data.put("view", this.view.copy());
        data.put("clips", this.clips.toData());

        MapType looks = new MapType();

        for (java.util.Map.Entry<String, RecapLook> look : this.looks.entrySet())
        {
            if (!look.getValue().isPlain())
            {
                looks.put(look.getKey(), look.getValue().toData());
            }
        }

        if (!looks.isEmpty())
        {
            data.put("looks", looks);
        }

        writeIds(data, "hidden_types", this.hiddenTypes);
        writeIds(data, "hidden_particles", this.hiddenParticles);
        data.putBool("hide_spectators", this.hideSpectators);
        data.putString("listener", this.listener);
        data.putInt("in", this.inPoint);
        data.putInt("out", this.outPoint);

        return data;
    }

    public static RecapRecord fromData(String id, MapType data)
    {
        RecapRecord record = new RecapRecord();

        record.id = id;
        record.name = data.getString("name", id);
        record.worldKey = data.getString("world_key", "");
        record.worldName = data.getString("world_name", "");
        record.worldTarget = data.getString("world_target", "");
        record.singleplayer = data.getBool("singleplayer", true);
        record.ticks = Math.max(0, data.getInt("ticks", 0));
        record.created = data.getLong("created", 0L);
        record.instant = data.getBool("instant", false);
        record.dimensions.copy(RecapDimensions.fromData(data.getMap("dimensions")));

        for (BaseType marker : data.getList("markers"))
        {
            if (BaseType.isNumeric(marker))
            {
                record.addMarker(marker.asNumeric().intValue());
            }
        }

        MapType names = data.getMap("marker_names");

        if (names != null)
        {
            for (String key : names.keys())
            {
                try
                {
                    record.markerNames.put(Integer.parseInt(key), names.getString(key));
                }
                catch (NumberFormatException e)
                {}
            }
        }

        MapType view = data.getMap("view");

        record.view = view == null ? new MapType() : (MapType) view.copy();
        BaseType clips = data.get("clips");

        if (clips != null)
        {
            record.clips.fromData(clips);
        }

        MapType looks = data.getMap("looks");

        if (looks != null)
        {
            for (String key : looks.keys())
            {
                record.looks.put(key, RecapLook.fromData(looks.getMap(key)));
            }
        }

        readIds(data, "hidden_types", record.hiddenTypes);
        readIds(data, "hidden_particles", record.hiddenParticles);
        record.hideSpectators = data.getBool("hide_spectators", false);
        record.listener = data.getString("listener", "");
        record.inPoint = Math.max(0, data.getInt("in", 0));
        record.outPoint = Math.max(0, data.getInt("out", 0));

        return record;
    }
}
