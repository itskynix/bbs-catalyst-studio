package mchorse.bbs_mod.ui.recap;

import mchorse.bbs_mod.recap.RecapRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class RecapHistory
{
    public static final int LIMIT = 100;

    public record State(String label, String merge, RecapRecord record, RecapLayout layout)
    {}

    private final List<State> states = new ArrayList<>();
    private int index;

    public void reset(String label, RecapRecord record, RecapLayout layout)
    {
        this.states.clear();
        this.states.add(new State(label, null, copy(record), layout.copy()));
        this.index = 0;
    }

    public boolean push(String label, String merge, RecapRecord record, RecapLayout layout)
    {
        if (this.states.isEmpty())
        {
            this.reset(label, record, layout);

            return false;
        }

        State current = this.states.get(this.index);

        if (current.record.sameEditable(record) && current.layout.same(layout))
        {
            return false;
        }

        while (this.states.size() > this.index + 1)
        {
            this.states.remove(this.states.size() - 1);
        }

        State state = new State(label, merge, copy(record), layout.copy());

        if (merge != null && this.index > 0 && merge.equals(current.merge))
        {
            this.states.set(this.index, state);

            State before = this.states.get(this.index - 1);

            if (before.record.sameEditable(record) && before.layout.same(layout))
            {
                this.states.remove(this.index);
                this.index -= 1;
            }

            return true;
        }

        this.states.add(state);
        this.index = this.states.size() - 1;

        while (this.states.size() > LIMIT)
        {
            this.states.remove(0);
            this.index -= 1;
        }

        return true;
    }

    public boolean canUndo()
    {
        return this.index > 0;
    }

    public boolean canRedo()
    {
        return this.index < this.states.size() - 1;
    }

    public State undo()
    {
        return this.canUndo() ? this.jump(this.index - 1) : null;
    }

    public State redo()
    {
        return this.canRedo() ? this.jump(this.index + 1) : null;
    }

    public State jump(int index)
    {
        if (index < 0 || index >= this.states.size())
        {
            return null;
        }

        this.index = index;

        return this.states.get(index);
    }

    public int getIndex()
    {
        return this.index;
    }

    public List<State> getStates()
    {
        return Collections.unmodifiableList(this.states);
    }

    private static RecapRecord copy(RecapRecord record)
    {
        return RecapRecord.fromData(record.id, record.toData());
    }
}
