package mchorse.bbs_mod.utils.categories;

import mchorse.bbs_mod.utils.NaturalOrderComparator;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public class CategoryTree
{
    public static List<String> paths(Categories categories, Collection<String> used)
    {
        Set<String> ordered = new LinkedHashSet<>();

        for (String path : categories.getPaths())
        {
            addWithAncestors(ordered, path);
        }

        Set<String> mentioned = new TreeSet<>((a, b) -> NaturalOrderComparator.compare(true, a, b));

        for (String path : used)
        {
            String normalized = CategoryPath.normalize(path);

            if (!normalized.isEmpty() && !ordered.contains(normalized))
            {
                mentioned.add(normalized);
            }
        }

        for (String path : mentioned)
        {
            addWithAncestors(ordered, path);
        }

        return new ArrayList<>(ordered);
    }

    public static Map<String, List<String>> byParent(List<String> paths)
    {
        Map<String, List<String>> children = new HashMap<>();

        for (String path : paths)
        {
            children.computeIfAbsent(CategoryPath.parent(path), (key) -> new ArrayList<>()).add(path);
        }

        return children;
    }

    private static void addWithAncestors(Set<String> ordered, String path)
    {
        if (path.isEmpty() || ordered.contains(path))
        {
            return;
        }

        addWithAncestors(ordered, CategoryPath.parent(path));
        ordered.add(path);
    }
}
