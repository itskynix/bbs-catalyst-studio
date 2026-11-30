package mchorse.bbs_mod.cubic.render;

import mchorse.bbs_mod.cubic.data.model.ModelGroup;
import net.minecraft.client.gl.VertexBuffer;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public class WeldGeometryCache
{
    private static final int MAX_ENTRIES = 16;

    private final List<Entry> entries = new ArrayList<>();

    public static class Entry
    {
        public final VertexBuffer vbo = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);

        public long key;
        public boolean valid;

        public Set<ModelGroup> cpuGroups;

        public boolean hasGeometry;

        public long lentEpoch = -1L;
    }

    public Entry find(long key)
    {
        for (Entry entry : this.entries)
        {
            if (entry.valid && entry.key == key)
            {
                return entry;
            }
        }

        return null;
    }

    public Entry acquire(long epoch)
    {
        for (Entry entry : this.entries)
        {
            if (entry.lentEpoch != epoch)
            {
                return entry;
            }
        }

        if (this.entries.size() < MAX_ENTRIES)
        {
            Entry entry = new Entry();

            this.entries.add(entry);

            return entry;
        }

        return null;
    }

    public void invalidate()
    {
        for (Entry entry : this.entries)
        {
            entry.valid = false;
            entry.cpuGroups = null;
        }
    }

    public void delete()
    {
        for (Entry entry : this.entries)
        {
            entry.vbo.close();
        }

        this.entries.clear();
    }
}
