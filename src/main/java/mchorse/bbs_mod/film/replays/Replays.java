package mchorse.bbs_mod.film.replays;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.core.ValueStableList;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

public class Replays extends ValueStableList<Replay>
{
    public Replays(String id)
    {
        super(id);
    }

    public Replay addReplay()
    {
        Replay replay = new Replay("");

        this.preNotify();
        this.add(replay);
        this.postNotify();

        return replay;
    }

    public Replay getById(String id)
    {
        return (Replay) this.get(id);
    }

    public void remove(Replay replay)
    {
        int index = CollectionUtils.getIndex(this.list, replay);

        if (CollectionUtils.inRange(this.list, index))
        {
            this.preNotify();
            this.list.remove(index);
            this.postNotify();
        }
    }

    public void removeRemote(String id)
    {
        Replay replay = this.getById(id);

        if (replay != null)
        {
            this.list.remove(replay);
        }
    }

    public Replay putRemote(String id, BaseType data)
    {
        Replay replay = this.getById(id);

        if (replay == null)
        {
            replay = new Replay(id);

            replay.fromData(data);
            replay.setId(id);
            this.add(replay);
        }
        else
        {
            replay.fromData(data);
        }

        return replay;
    }

    public void reorder(List<String> ids)
    {
        List<Replay> ordered = new ArrayList<>();

        for (String id : ids)
        {
            Replay replay = this.getById(id);

            if (replay != null && !ordered.contains(replay))
            {
                ordered.add(replay);
            }
        }

        for (Replay replay : this.list)
        {
            if (!ordered.contains(replay))
            {
                ordered.add(replay);
            }
        }

        this.list.clear();
        this.list.addAll(ordered);
    }

    @Override
    protected Replay create(String id)
    {
        return new Replay(id);
    }
}
