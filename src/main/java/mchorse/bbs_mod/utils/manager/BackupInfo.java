package mchorse.bbs_mod.utils.manager;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.ListType;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.List;

public class BackupInfo
{
    public String key = "";
    public long time;
    public long size;
    public boolean manual;
    public String label = "";

    public boolean summarized;
    public boolean readable = true;
    public int actors;
    public int clips;
    public int duration;

    public MapType toData()
    {
        MapType data = new MapType();

        data.putString("key", this.key);
        data.putLong("time", this.time);
        data.putLong("size", this.size);
        data.putBool("manual", this.manual);
        data.putString("label", this.label);
        data.putBool("summarized", this.summarized);
        data.putBool("readable", this.readable);
        data.putInt("actors", this.actors);
        data.putInt("clips", this.clips);
        data.putInt("duration", this.duration);

        return data;
    }

    public static BackupInfo fromData(MapType data)
    {
        BackupInfo info = new BackupInfo();

        info.key = data.getString("key");
        info.time = data.getLong("time");
        info.size = data.getLong("size");
        info.manual = data.getBool("manual");
        info.label = data.getString("label");
        info.summarized = data.getBool("summarized");
        info.readable = data.getBool("readable", true);
        info.actors = data.getInt("actors");
        info.clips = data.getInt("clips");
        info.duration = data.getInt("duration");

        return info;
    }

    public static ListType toList(List<BackupInfo> infos)
    {
        ListType list = new ListType();

        for (BackupInfo info : infos)
        {
            list.add(info.toData());
        }

        return list;
    }

    public static List<BackupInfo> fromList(BaseType data)
    {
        List<BackupInfo> infos = new ArrayList<>();

        if (data != null && data.isList())
        {
            for (BaseType entry : data.asList())
            {
                if (entry.isMap())
                {
                    infos.add(fromData(entry.asMap()));
                }
            }
        }

        return infos;
    }
}
