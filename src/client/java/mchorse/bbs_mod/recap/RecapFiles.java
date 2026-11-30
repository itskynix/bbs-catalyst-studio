package mchorse.bbs_mod.recap;

import java.io.File;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * How a recap's name becomes the name of its folder: whatever the file system refuses is taken
 * out, and a name already used gets a number after it, so no recap is ever written over another.
 */
public final class RecapFiles
{
    private static final int LIMIT = 60;
    private static final Pattern REFUSED = Pattern.compile("[<>:\"/\\\\|?*\\x00-\\x1f\\x7f]");
    /* Names Windows keeps for its devices, with or without an extension */
    private static final Pattern DEVICE = Pattern.compile("(con|prn|aux|nul|com[0-9]|lpt[0-9])(\\..*)?");

    private RecapFiles()
    {}

    /** The folder name for a recap's name; never empty, hidden or one the system refuses. */
    public static String folderName(String name)
    {
        String clean = name == null ? "" : REFUSED.matcher(name).replaceAll(" ");

        clean = trim(clean.replaceAll("\\s+", " "));

        if (clean.length() > LIMIT)
        {
            /* Never between the two halves of one character */
            int end = Character.isHighSurrogate(clean.charAt(LIMIT - 1)) ? LIMIT - 1 : LIMIT;

            clean = trim(clean.substring(0, end));
        }

        if (clean.isEmpty())
        {
            return "recap";
        }

        return DEVICE.matcher(clean.toLowerCase(Locale.ROOT)).matches() ? "_" + clean : clean;
    }

    /* A folder may not end in a dot or a space, and a leading dot would hide it from the list */
    private static String trim(String name)
    {
        int start = 0;
        int end = name.length();

        while (start < end && (name.charAt(start) == '.' || name.charAt(start) == ' '))
        {
            start += 1;
        }

        while (end > start && (name.charAt(end - 1) == '.' || name.charAt(end - 1) == ' '))
        {
            end -= 1;
        }

        return name.substring(start, end);
    }

    /** The name itself, or with the first number whose folder in {@code home} is not taken. */
    public static String freeName(File home, String name)
    {
        String candidate = name;

        for (int i = 2; new File(home, folderName(candidate)).exists(); i++)
        {
            candidate = suffixed(name, i);
        }

        return candidate;
    }

    /** The folder a recap of this name should have in {@code home}; {@code own} counts as free. */
    public static File freeFolder(File home, String name, File own)
    {
        File folder = new File(home, folderName(name));

        for (int i = 2; folder.exists() && !folder.equals(own); i++)
        {
            folder = new File(home, folderName(suffixed(name, i)));
        }

        return folder;
    }

    /* The number stays even when the name is long enough to be cut */
    private static String suffixed(String name, int number)
    {
        String suffix = " " + number;
        String base = folderName(name);

        if (base.length() + suffix.length() > LIMIT)
        {
            base = folderName(base.substring(0, LIMIT - suffix.length()));
        }
        else
        {
            base = name;
        }

        return base + suffix;
    }
}
