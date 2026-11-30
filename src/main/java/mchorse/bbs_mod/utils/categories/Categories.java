package mchorse.bbs_mod.utils.categories;

import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.settings.values.core.StableIds;
import mchorse.bbs_mod.settings.values.core.ValueStableList;
import mchorse.bbs_mod.utils.colors.Colors;
import mchorse.bbs_mod.utils.CollectionUtils;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class Categories extends ValueStableList<Category>
{
    public Categories(String id)
    {
        super(id);
    }

    @Override
    protected Category create(String id)
    {
        return new Category(id);
    }

    @Override
    public void fromData(BaseType data)
    {
        this.list.clear();

        if (!data.isList())
        {
            return;
        }

        for (BaseType item : data.asList())
        {
            Category category = this.create("");

            if (item.isString())
            {
                category.path.set(CategoryPath.normalize(item.asString()));
            }
            else
            {
                category.fromData(item);
                category.path.set(CategoryPath.normalize(category.path.get()));

                if (item.isMap())
                {
                    category.setId(item.asMap().getString(StableIds.KEY));
                }
            }

            if (!category.path.get().isEmpty() && this.getByPath(category.path.get()) == null)
            {
                this.add(category);
            }
        }
    }

    public Category getByPath(String path)
    {
        for (Category category : this.list)
        {
            if (category.path.get().equals(path))
            {
                return category;
            }
        }

        return null;
    }

    public List<String> getPaths()
    {
        List<String> paths = new ArrayList<>();

        for (Category category : this.list)
        {
            paths.add(category.path.get());
        }

        return paths;
    }

    public Category ensure(String path)
    {
        String normalized = CategoryPath.normalize(path);

        if (normalized.isEmpty())
        {
            return null;
        }

        Category existing = this.getByPath(normalized);

        if (existing != null)
        {
            return existing;
        }

        String parent = CategoryPath.parent(normalized);

        this.ensure(parent);

        Category category = this.create("");

        category.path.set(normalized);

        if (parent.isEmpty())
        {
            category.color.set(Colors.randomBright());
        }

        this.add(category);

        return category;
    }

    public boolean isExpanded(String path)
    {
        Category category = this.getByPath(path);

        return category == null || category.expanded.get();
    }

    public void setExpanded(String path, boolean expanded)
    {
        Category category = this.ensure(path);

        if (category != null)
        {
            category.expanded.set(expanded);
        }
    }

    public void removeRecord(String path)
    {
        Iterator<Category> it = this.list.iterator();

        while (it.hasNext())
        {
            if (it.next().path.get().equals(path))
            {
                it.remove();
            }
        }
    }

    public void moveBefore(String path, String before)
    {
        Category category = this.ensure(path);

        if (category == null)
        {
            return;
        }

        if (!before.isEmpty())
        {
            this.ensure(before);
        }

        List<Category> subtree = new ArrayList<>();

        for (Category other : this.list)
        {
            if (CategoryPath.isInside(other.path.get(), path))
            {
                subtree.add(other);
            }
        }

        for (Category record : subtree)
        {
            int index = CollectionUtils.getIndex(this.list, record);

            if (index >= 0)
            {
                this.list.remove(index);
            }
        }

        Category target = before.isEmpty() ? null : this.getByPath(before);
        int at = target == null ? this.list.size() : CollectionUtils.getIndex(this.list, target);

        this.list.addAll(at < 0 ? this.list.size() : at, subtree);
    }

    public void renameSubtree(String from, String to)
    {
        for (Category category : this.list)
        {
            String path = category.path.get();
            String moved = CategoryPath.reparent(path, from, to);

            if (!moved.equals(path))
            {
                category.path.set(moved);
            }
        }
    }
}
