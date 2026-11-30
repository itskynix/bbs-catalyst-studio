package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.graphics.window.Window;
import mchorse.bbs_mod.ui.utils.bones.UIBoneTreeList;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public class UIPhysicsBoneList extends UIBoneTreeList
{
    public UIPhysicsBoneList(Consumer<List<String>> callback)
    {
        super(callback);

        this.multi();
    }

    @Override
    protected void applySelectionOnClick(int index)
    {
        int anchor = this.current.isEmpty() ? -1 : this.current.get(0);

        if (!this.isFiltering() || !this.multi || !Window.isShiftPressed() || !this.exists(anchor))
        {
            super.applySelectionOnClick(index);

            return;
        }

        List<String> visible = this.visible();
        int to = visible.indexOf(this.getList().get(index));
        int from = visible.indexOf(this.getList().get(anchor));

        if (from < 0 || to < 0)
        {
            this.addIndex(index);

            return;
        }

        int step = from > to ? -1 : 1;

        for (int i = from; i != to + step; i += step)
        {
            this.addIndex(this.getList().indexOf(visible.get(i)));
        }
    }

    protected List<String> visible()
    {
        List<String> visible = new ArrayList<>();

        for (int i = 0; ; i++)
        {
            String element = this.getElementAt(i);

            if (element == null)
            {
                break;
            }

            visible.add(element);
        }

        return visible;
    }
}
