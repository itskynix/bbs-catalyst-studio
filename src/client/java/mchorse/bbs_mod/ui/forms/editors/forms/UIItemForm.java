package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.ui.utils.icons.Icons;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormEffectsPanel;
import mchorse.bbs_mod.forms.forms.ItemForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIItemFormPanel;

public class UIItemForm extends UIForm<ItemForm>
{
    public UIItemForm()
    {
        super();

        this.defaultPanel = new UIItemFormPanel(this);

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_ITEM_TITLE, ItemForm.ICON);
        this.registerDefaultPanels();
        this.registerPanel(new mchorse.bbs_mod.ui.forms.editors.panels.UILatticeFormPanel<>(this), UIKeys.FORMS_EDITORS_LATTICE, Icons.LATTICE);
        this.registerMaskPanel();
        this.registerPanel(new UIFormEffectsPanel<ItemForm>(this, (f) -> f.fx), UIKeys.FORMS_EDITORS_EFFECTS, Icons.DISSOLVE_SHATTER);
    }
}