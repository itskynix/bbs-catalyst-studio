package mchorse.bbs_mod.film.markers;

import mchorse.bbs_mod.settings.values.core.ValueStableList;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class FilmMarkers extends ValueStableList<FilmMarker>
{
    public FilmMarkers(String id)
    {
        super(id);
    }

    public FilmMarker addMarker(int tick)
    {
        FilmMarker marker = new FilmMarker("");

        marker.tick.set(Math.max(0, tick));
        marker.color.set(FilmMarker.randomBrightColor());

        this.preNotify();
        this.add(marker);
        this.postNotify();

        return marker;
    }

    public void remove(FilmMarker marker)
    {
        int index = CollectionUtils.getIndex(this.list, marker);

        if (CollectionUtils.inRange(this.list, index))
        {
            this.preNotify();
            this.list.remove(index);
            this.postNotify();
        }
    }

    public FilmMarker getById(String id)
    {
        return (FilmMarker) this.get(id);
    }

    public FilmMarker getAt(int tick)
    {
        for (FilmMarker marker : this.list)
        {
            if (marker.tick.get() == tick)
            {
                return marker;
            }
        }

        return null;
    }

    public List<FilmMarker> getSorted()
    {
        List<FilmMarker> sorted = new ArrayList<>(this.list);

        sorted.sort(Comparator.comparingInt((marker) -> marker.tick.get()));

        return sorted;
    }

    public int findNextTick(int tick)
    {
        int output = Integer.MAX_VALUE;

        for (FilmMarker marker : this.list)
        {
            int markerTick = marker.tick.get();

            if (markerTick > tick)
            {
                output = Math.min(output, markerTick);
            }
        }

        return output == Integer.MAX_VALUE ? tick : output;
    }

    public int findPreviousTick(int tick)
    {
        int output = Integer.MIN_VALUE;

        for (FilmMarker marker : this.list)
        {
            int markerTick = marker.tick.get();

            if (markerTick < tick)
            {
                output = Math.max(output, markerTick);
            }
        }

        return output == Integer.MIN_VALUE ? tick : output;
    }

    @Override
    protected FilmMarker create(String id)
    {
        return new FilmMarker(id);
    }
}
