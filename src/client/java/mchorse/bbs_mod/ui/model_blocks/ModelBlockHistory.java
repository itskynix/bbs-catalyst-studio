package mchorse.bbs_mod.ui.model_blocks;

import mchorse.bbs_mod.blocks.entities.ModelProperties;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;

import java.util.ArrayList;
import java.util.List;

public class ModelBlockHistory
{
    private static final int LIMIT = 100;
    private static final int SETTLE_TICKS = 6;

    private record Step(String key, MapType data) {}

    private final List<Step> steps = new ArrayList<>();
    private int index;
    private String pending;
    private int quiet;

    public ModelBlockHistory(ModelProperties properties)
    {
        this.steps.add(read(properties));
    }

    private static Step read(ModelProperties properties)
    {
        MapType data = (MapType) properties.toData().copy();

        return new Step(DataToString.toString(data), data);
    }

    public void poll(ModelProperties properties, boolean busy)
    {
        Step now = read(properties);

        if (now.key.equals(this.steps.get(this.index).key))
        {
            this.pending = null;
        }
        else if (!now.key.equals(this.pending))
        {
            this.pending = now.key;
            this.quiet = 0;
        }
        else if (!busy && ++this.quiet >= SETTLE_TICKS)
        {
            this.push(now);
        }
    }

    public void commit(ModelProperties properties)
    {
        Step now = read(properties);

        if (!now.key.equals(this.steps.get(this.index).key))
        {
            this.push(now);
        }

        this.pending = null;
    }

    private void push(Step step)
    {
        while (this.steps.size() > this.index + 1)
        {
            this.steps.remove(this.steps.size() - 1);
        }

        this.steps.add(step);

        if (this.steps.size() > LIMIT)
        {
            this.steps.remove(0);
        }

        this.index = this.steps.size() - 1;
        this.pending = null;
    }

    public boolean undo(ModelProperties properties)
    {
        this.commit(properties);

        if (this.index <= 0)
        {
            return false;
        }

        this.index -= 1;
        this.apply(properties);

        return true;
    }

    public boolean redo(ModelProperties properties)
    {
        this.commit(properties);

        if (this.index >= this.steps.size() - 1)
        {
            return false;
        }

        this.index += 1;
        this.apply(properties);

        return true;
    }

    private void apply(ModelProperties properties)
    {
        MapType data = this.steps.get(this.index).data;

        properties.fromData((MapType) data.copy());
        this.steps.set(this.index, new Step(read(properties).key, data));
        this.pending = null;
    }

    public boolean canUndo()
    {
        return this.index > 0 || this.pending != null;
    }

    public boolean canRedo()
    {
        return this.pending == null && this.index < this.steps.size() - 1;
    }
}
