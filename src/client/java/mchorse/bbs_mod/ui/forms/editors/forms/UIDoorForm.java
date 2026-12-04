package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.forms.DoorForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIDoorFormPanel;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormEffectsPanel;
import mchorse.bbs_mod.ui.utils.icons.Icons;

public class UIDoorForm extends UIForm<DoorForm>
{
    public UIDoorForm()
    {
        super();

        this.defaultPanel = new UIDoorFormPanel(this);

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_DOOR_TITLE, DoorForm.ICON);
        this.registerDefaultPanels();
        this.registerMaskPanel();
        this.registerPanel(new UIFormEffectsPanel<DoorForm>(this, (f) -> f.fx), UIKeys.FORMS_EDITORS_EFFECTS, Icons.DISSOLVE_SHATTER);
    }
}
