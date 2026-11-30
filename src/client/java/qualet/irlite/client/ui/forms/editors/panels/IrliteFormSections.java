package qualet.irlite.client.ui.forms.editors.panels;

import mchorse.bbs_mod.l10n.keys.IKey;
import mchorse.bbs_mod.ui.framework.elements.UIElement;
import mchorse.bbs_mod.ui.framework.elements.UISection;

public final class IrliteFormSections
{
    private static final int SECTION_GAP = 3;

    public static UIElement section(String title, UIElement... fields)
    {
        return section(IKey.constant(title), fields);
    }

    public static UIElement section(IKey title, UIElement... fields)
    {
        UISection section = new UISection(title);
        section.fields.add(fields);
        return section;
    }

    public static UIElement spaced(String title, UIElement... fields)
    {
        return section(title, fields).marginTop(SECTION_GAP);
    }

    public static UIElement spaced(IKey title, UIElement... fields)
    {
        return section(title, fields).marginTop(SECTION_GAP);
    }

    private IrliteFormSections()
    {
    }
}
