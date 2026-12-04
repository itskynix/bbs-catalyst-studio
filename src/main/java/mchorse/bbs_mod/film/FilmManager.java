package mchorse.bbs_mod.film;

import mchorse.bbs_mod.data.migration.FilmStableIds;
import mchorse.bbs_mod.data.migration.IDataMigration;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.manager.BaseManager;
import mchorse.bbs_mod.utils.manager.storage.CompressedDataStorage;

import java.io.File;
import java.util.List;
import java.util.function.Supplier;

public class FilmManager extends BaseManager<Film>
{
    public FilmManager(Supplier<File> folder)
    {
        super(folder);

        this.backUps = true;
        this.storage = new CompressedDataStorage();
    }

    @Override
    protected List<IDataMigration> getMigrations()
    {
        return List.of(new FilmStableIds());
    }

    @Override
    protected MapType summarize(MapType data)
    {
        MapType summary = new MapType();
        int clips = 0;
        int duration = 0;

        if (data.has("camera", BaseType.TYPE_LIST))
        {
            for (BaseType clip : data.getList("camera"))
            {
                if (clip.isMap())
                {
                    clips += 1;
                    duration = Math.max(duration, clip.asMap().getInt("tick") + clip.asMap().getInt("duration", 1));
                }
            }
        }

        summary.putInt("actors", data.has("replays", BaseType.TYPE_LIST) ? data.getList("replays").size() : 0);
        summary.putInt("clips", clips);
        summary.putInt("duration", duration);

        return summary;
    }

    @Override
    protected Film createData(String id, MapType mapType)
    {
        Film film = new Film();

        if (mapType != null)
        {
            film.fromData(mapType);
        }

        return film;
    }

    @Override
    protected String getExtension()
    {
        return ".dat";
    }
}