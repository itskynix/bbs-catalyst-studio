package mchorse.bbs_mod.physics.client.forms;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;
import mchorse.bbs_mod.ui.forms.editors.panels.UIFormPanel;
import mchorse.bbs_mod.ui.utils.icons.Icon;

import java.util.function.Function;

public class UISoftForm<T extends Form> extends UIForm<T>
{
    public UISoftForm(Function<UIForm<T>, UIFormPanel<T>> panel, IKey title, Icon icon)
    {
        super();

        this.defaultPanel = panel.apply(this);

        this.registerPanel(this.defaultPanel, title, icon);
        this.registerDefaultPanels();
    }
}
