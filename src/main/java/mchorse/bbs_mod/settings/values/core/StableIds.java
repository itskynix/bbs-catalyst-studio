package mchorse.bbs_mod.settings.values.core;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

public final class StableIds
{
    public static final String KEY = "id";

    private static final int LENGTH = 8;

    private StableIds()
    {}

    public static String generate()
    {
        while (true)
        {
            String id = String.format("%08x", ThreadLocalRandom.current().nextInt());

            if (hasLetter(id))
            {
                return id;
            }
        }
    }

    public static boolean isStableId(String id)
    {
        if (id == null || id.length() != LENGTH || !hasLetter(id))
        {
            return false;
        }

        for (int i = 0; i < id.length(); i++)
        {
            char c = id.charAt(i);

            if ((c < '0' || c > '9') && (c < 'a' || c > 'f'))
            {
                return false;
            }
        }

        return true;
    }

    public static String fromLegacyIndex(int index, Collection<String> taken)
    {
        for (int attempt = 0; ; attempt++)
        {
            String seed = "bbs:legacy-list:" + index + ":" + attempt;
            String id = UUID.nameUUIDFromBytes(seed.getBytes(StandardCharsets.UTF_8)).toString().substring(0, LENGTH);

            if (isStableId(id) && !taken.contains(id))
            {
                return id;
            }
        }
    }

    private static boolean hasLetter(String id)
    {
        for (int i = 0; i < id.length(); i++)
        {
            char c = id.charAt(i);

            if (c >= 'a' && c <= 'f')
            {
                return true;
            }
        }

        return false;
    }
}
