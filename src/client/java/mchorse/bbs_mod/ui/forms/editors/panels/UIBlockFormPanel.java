package mchorse.bbs_mod.ui.forms.editors.panels;

import mchorse.bbs_mod.forms.forms.BlockForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.widgets.UIBlockStateEditor;
import mchorse.bbs_mod.ui.utils.values.UIValues;

public class UIBlockFormPanel extends UIFormPanel<BlockForm>
{
    public UIBlockStateEditor stateEditor;

    public UIBlockFormPanel(UIForm editor)
    {
        super(editor);

        this.stateEditor = new UIBlockStateEditor((blockState) -> this.form.blockState.set(blockState));

        this.options.add(UIValues.color(() -> this.form.color).withAlpha(), this.stateEditor,
            UIValues.toggle(UIKeys.FORMS_EDITORS_DOOR_COLLISION, () -> this.form.collision).tooltip(UIKeys.FORMS_EDITORS_OPENABLE_COLLISION_TOOLTIP));
    }

    @Override
    public void finishEdit()
    {
        super.finishEdit();
    }

    @Override
    public void startEdit(BlockForm form)
    {
        super.startEdit(form);

        this.stateEditor.setBlockState(this.form.blockState.get());
    }
}