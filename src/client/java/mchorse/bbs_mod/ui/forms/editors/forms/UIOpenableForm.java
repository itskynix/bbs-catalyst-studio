package mchorse.bbs_mod.ui.forms.editors.forms;

import mchorse.bbs_mod.forms.forms.OpenableForm;
import mchorse.bbs_mod.ui.UIKeys;
import mchorse.bbs_mod.ui.forms.editors.panels.UIOpenableFormPanel;

public class UIOpenableForm extends UIForm<OpenableForm>
{
    public UIOpenableForm()
    {
        super();

        this.defaultPanel = new UIOpenableFormPanel(this);

        this.registerPanel(this.defaultPanel, UIKeys.FORMS_EDITORS_OPENABLE_TITLE, OpenableForm.ICON);
        this.registerDefaultPanels();
        this.registerMaskPanel();
        this.attachFx((f) -> f.fx);
    }
}
