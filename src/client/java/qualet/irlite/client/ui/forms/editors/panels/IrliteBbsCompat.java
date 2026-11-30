package qualet.irlite.client.ui.forms.editors.panels;

public final class IrliteBbsCompat
{
    public static final boolean SECTIONS =
        classExists("mchorse.bbs_mod.ui.framework.elements.UISection");

    private static boolean classExists(String name)
    {
        try
        {
            Class.forName(name, false, IrliteBbsCompat.class.getClassLoader());
            return true;
        }
        catch (Throwable t)
        {
            return false;
        }
    }

    private IrliteBbsCompat()
    {
    }
}
