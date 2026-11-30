package mchorse.bbs_mod.cubic.jem;

import java.util.Arrays;
import java.util.stream.Stream;

public final class CemNames
{
    private static final String BABY = "_baby";

    private static final String[] CLIMATES = {"cold_", "warm_"};

    private static final String[] MATERIAL_LAYERS = {
        "_outer", "_saddle", "_armor", "_decor", "_patch", "_collar", "_wool", "_undercoat", "_harness", "_ropes"
    };

    private static final String[] LAYERS = Stream.concat(Arrays.stream(MATERIAL_LAYERS), Stream.of("_charge")).toArray(String[]::new);

    public record Layer(String base, String name)
    {}

    private CemNames()
    {}

    public static Layer layer(String file)
    {
        String name = file;
        String layer = null;

        for (boolean stripped = true; stripped; )
        {
            stripped = false;

            for (String suffix : MATERIAL_LAYERS)
            {
                if (name.endsWith(suffix) && name.length() > suffix.length())
                {
                    String part = suffix.substring(1);

                    layer = layer == null ? part : part + "_" + layer;
                    name = name.substring(0, name.length() - suffix.length());
                    stripped = true;
                }
            }
        }

        return layer == null ? null : new Layer(name, layer);
    }

    public static String entity(String file)
    {
        String name = stripDigits(file.replace(BABY, ""));

        for (String climate : CLIMATES)
        {
            if (name.startsWith(climate))
            {
                name = name.substring(climate.length());
            }
        }

        for (boolean stripped = true; stripped; )
        {
            stripped = false;

            for (String suffix : LAYERS)
            {
                if (name.endsWith(suffix) && name.length() > suffix.length())
                {
                    name = stripDigits(name.substring(0, name.length() - suffix.length()));
                    stripped = true;
                }
            }
        }

        return name;
    }

    public static boolean baby(String file)
    {
        return file.contains(BABY);
    }

    public static String stripDigits(String name)
    {
        int end = name.length();

        while (end > 0 && Character.isDigit(name.charAt(end - 1)))
        {
            end -= 1;
        }

        return name.substring(0, end);
    }
}
