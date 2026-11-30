package mchorse.bbs_mod.cubic;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public interface IBoneHierarchy
{
    public Collection<String> getRootGroupKeys();

    public Collection<String> getDirectChildrenKeys(String key);

    public String getParentGroupKey(String key);

    public default Collection<String> getAllChildrenKeys(String key)
    {
        List<String> out = new ArrayList<>();

        for (String child : this.getDirectChildrenKeys(key))
        {
            this.collectGroupAndDescendants(child, out);
        }

        return out;
    }

    public default Collection<String> getAdjacentGroups(String groupName)
    {
        String parent = this.getParentGroupKey(groupName);

        return parent == null ? this.getRootGroupKeys() : this.getDirectChildrenKeys(parent);
    }

    public default Collection<String> getHierarchyGroups(String groupName)
    {
        List<String> groups = new ArrayList<>();
        String bone = groupName;

        while (bone != null)
        {
            groups.add(bone);

            bone = this.getParentGroupKey(bone);
        }

        return groups;
    }

    public default List<String> getGroupKeysInHierarchyOrder()
    {
        List<String> out = new ArrayList<>();

        for (String root : this.getRootGroupKeys())
        {
            this.collectGroupAndDescendants(root, out);
        }

        return out;
    }

    public default void collectGroupAndDescendants(String name, List<String> out)
    {
        out.add(name);

        for (String child : this.getDirectChildrenKeys(name))
        {
            this.collectGroupAndDescendants(child, out);
        }
    }
}
