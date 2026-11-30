package mchorse.bbs_mod.utils.watchdog;

import mchorse.bbs_mod.utils.Pair;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public class WatchDogProxy implements IWatchDogListener
{
    private static final int FLUSH_DELAY = 10;

    private List<IWatchDogListener> listeners = new ArrayList<>();
    private List<Pair<Path, WatchDogEvent>> queue = new ArrayList<>();
    private int tick;

    public void register(IWatchDogListener listener)
    {
        this.listeners.add(listener);
    }

    public void tick()
    {
        if (this.queue.isEmpty())
        {
            return;
        }

        this.tick -= 1;

        if (this.tick > 0)
        {
            return;
        }

        List<Pair<Path, WatchDogEvent>> batch = new ArrayList<>(this.queue);

        this.queue.clear();

        for (Pair<Path, WatchDogEvent> pair : batch)
        {
            for (IWatchDogListener listener : this.listeners)
            {
                listener.accept(pair.a, pair.b);
            }
        }
    }

    @Override
    public void accept(Path path, WatchDogEvent event)
    {
        this.tick = FLUSH_DELAY;

        for (Pair<Path, WatchDogEvent> pair : this.queue)
        {
            if (pair.b == event && pair.a.equals(path))
            {
                return;
            }
        }

        this.queue.add(new Pair<>(path, event));
    }
}
