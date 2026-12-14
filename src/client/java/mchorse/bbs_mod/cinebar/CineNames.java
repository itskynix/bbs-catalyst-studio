package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.forms.forms.Form;
import mchorse.bbs_mod.utils.clips.Clip;

import java.util.Locale;

public final class CineNames
{
    private CineNames()
    {}

    public static String title(String kind)
    {
        String spaced = kind.replace('_', ' ').replaceAll("([a-z])([A-Z])", "$1 $2").trim().toLowerCase(Locale.ROOT);

        if (spaced.isEmpty())
        {
            return spaced;
        }

        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    public static void tag(Clip clip, String kind)
    {
        clip.title.set(title(kind));
        clip.scripted.set(true);
    }

    public static boolean isScripted(Form form)
    {
        return form != null && form.scripted.get();
    }
}
