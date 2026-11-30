package mchorse.bbs_mod.api.events;

import mchorse.bbs_mod.forms.FormArchitect;

public class RegisterFormsEvent
{
    public final FormArchitect forms;

    public RegisterFormsEvent(FormArchitect forms)
    {
        this.forms = forms;
    }
}
