package mchorse.bbs_mod.ui.model_editor;

import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.settings.values.core.ValueGroup;
import mchorse.bbs_mod.utils.undo.IUndo;

public class ModelEditUndo implements IUndo<ValueGroup>
{
    private final UIModelEditorPanel panel;
    private final String label;
    private final String key;
    private final MapType modelBefore;
    private MapType modelAfter;
    private final MapType configBefore;
    private MapType configAfter;
    private final String renameFrom;
    private final String renameTo;

    private boolean mergeable = true;

    public ModelEditUndo(UIModelEditorPanel panel, String label, String key, MapType modelBefore, MapType modelAfter)
    {
        this(panel, label, key, modelBefore, modelAfter, null, null, null, null);
    }

    public ModelEditUndo(UIModelEditorPanel panel, String label, String key, MapType modelBefore, MapType modelAfter, MapType configBefore, MapType configAfter, String renameFrom, String renameTo)
    {
        this.panel = panel;
        this.label = label;
        this.key = key;
        this.modelBefore = modelBefore;
        this.modelAfter = modelAfter;
        this.configBefore = configBefore;
        this.configAfter = configAfter;
        this.renameFrom = renameFrom;
        this.renameTo = renameTo;
    }

    @Override
    public String toString()
    {
        return this.label;
    }

    @Override
    public IUndo<ValueGroup> noMerging()
    {
        this.mergeable = false;

        return this;
    }

    @Override
    public boolean isMergeable(IUndo<ValueGroup> undo)
    {
        return this.mergeable && this.key != null && undo instanceof ModelEditUndo other && this.key.equals(other.key);
    }

    @Override
    public void merge(IUndo<ValueGroup> undo)
    {
        ModelEditUndo other = (ModelEditUndo) undo;

        this.modelAfter = other.modelAfter;

        if (other.configAfter != null)
        {
            this.configAfter = other.configAfter;
        }
    }

    @Override
    public void undo(ValueGroup context)
    {
        this.panel.restoreModel(this.modelBefore, this.configBefore);

        if (this.renameFrom != null)
        {
            this.panel.renameAnimations(this.renameTo, this.renameFrom);
        }
    }

    @Override
    public void redo(ValueGroup context)
    {
        this.panel.restoreModel(this.modelAfter, this.configAfter);

        if (this.renameFrom != null)
        {
            this.panel.renameAnimations(this.renameFrom, this.renameTo);
        }
    }
}
