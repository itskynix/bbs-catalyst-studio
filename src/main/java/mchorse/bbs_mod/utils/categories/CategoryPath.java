package mchorse.bbs_mod.utils.categories;

public class CategoryPath
{
    public static final String SEPARATOR = "/";

    public static final int MAX_DEPTH = 8;

    public static String normalize(String raw)
    {
        if (raw == null)
        {
            return "";
        }

        StringBuilder builder = new StringBuilder();
        int depth = 0;

        for (String segment : raw.split(SEPARATOR))
        {
            String trimmed = segment.trim();

            if (trimmed.isEmpty())
            {
                continue;
            }

            if (depth >= MAX_DEPTH)
            {
                break;
            }

            if (depth > 0)
            {
                builder.append(SEPARATOR);
            }

            builder.append(trimmed);

            depth += 1;
        }

        return builder.toString();
    }

    public static String name(String path)
    {
        int index = path.lastIndexOf(SEPARATOR);

        return index < 0 ? path : path.substring(index + 1);
    }

    public static String parent(String path)
    {
        int index = path.lastIndexOf(SEPARATOR);

        return index < 0 ? "" : path.substring(0, index);
    }

    public static String join(String parent, String name)
    {
        return normalize(parent.isEmpty() ? name : parent + SEPARATOR + name);
    }

    public static int depth(String path)
    {
        if (path.isEmpty())
        {
            return 0;
        }

        int depth = 1;

        for (int i = 0; i < path.length(); i++)
        {
            if (path.charAt(i) == '/')
            {
                depth += 1;
            }
        }

        return depth;
    }

    public static boolean isInside(String path, String ancestor)
    {
        if (ancestor.isEmpty())
        {
            return !path.isEmpty();
        }

        return path.equals(ancestor) || path.startsWith(ancestor + SEPARATOR);
    }

    public static String reparent(String path, String from, String to)
    {
        if (from.isEmpty() || !isInside(path, from))
        {
            return path;
        }

        return normalize(to + path.substring(from.length()));
    }
}
