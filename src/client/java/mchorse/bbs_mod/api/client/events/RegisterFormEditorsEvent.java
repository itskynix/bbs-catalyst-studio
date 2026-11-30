package mchorse.bbs_mod.api.client.events;

import mchorse.bbs_mod.ui.forms.editors.UIFormEditor;
import mchorse.bbs_mod.ui.forms.editors.forms.UIForm;

import java.util.function.Supplier;

public class RegisterFormEditorsEvent
{
    public void register(Class clazz, Supplier<UIForm> supplier)
    {
        UIFormEditor.register(clazz, supplier);
    }
}
