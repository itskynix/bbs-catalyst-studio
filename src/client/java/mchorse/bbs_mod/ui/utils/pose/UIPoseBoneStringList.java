package mchorse.bbs_mod.ui.utils.pose;

import mchorse.bbs_mod.ui.utils.bones.UIBoneTreeList;

import java.util.List;
import java.util.function.Consumer;

public class UIPoseBoneStringList extends UIBoneTreeList
{
    public UIPoseBoneStringList(Consumer<List<String>> callback)
    {
        super(callback);

        this.multi();
    }
}
