package mchorse.bbs_mod.cubic.jem;

import org.joml.Vector3f;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CemHierarchy
{
    public static final CemHierarchy NONE = new CemHierarchy(Collections.emptyMap(), Collections.emptyMap());

    public final Map<String, String> parents;

    public final Map<String, Vector3f> pivots;

    public final Map<String, Vector3f> offsets;

    public CemHierarchy(Map<String, String> parents, Map<String, Vector3f> pivots)
    {
        this(parents, pivots, Collections.emptyMap());
    }

    public CemHierarchy(Map<String, String> parents, Map<String, Vector3f> pivots, Map<String, Vector3f> offsets)
    {
        this.parents = Collections.unmodifiableMap(new LinkedHashMap<>(parents));
        this.pivots = Collections.unmodifiableMap(new LinkedHashMap<>(pivots));
        this.offsets = Collections.unmodifiableMap(new LinkedHashMap<>(offsets));
    }

    public CemHierarchy withParents(Map<String, String> overrides)
    {
        if (overrides == null || overrides.isEmpty())
        {
            return this;
        }

        Map<String, String> merged = new LinkedHashMap<>(this.parents);

        merged.putAll(overrides);

        return new CemHierarchy(merged, this.pivots, this.offsets);
    }

    public boolean isEmpty()
    {
        return this.parents.isEmpty() && this.pivots.isEmpty();
    }
}
