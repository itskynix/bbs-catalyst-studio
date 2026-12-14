package mchorse.bbs_mod.cinebar;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.data.DataToString;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.forms.FormUtils;
import mchorse.bbs_mod.forms.forms.Form;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;

public final class CineCharacterRegistry
{
    private static final Pattern NAME = Pattern.compile("^[A-Za-z0-9_-]{1,32}$");

    public static final String SPEC_PREFIX = "char:";

    private static Path directoryOverride;

    private CineCharacterRegistry()
    {}

    public static Path getDirectory()
    {
        return directoryOverride != null ? directoryOverride : FabricLoader.getInstance().getConfigDir().resolve("bbs").resolve("cine_characters");
    }

    static void setDirectory(Path directory)
    {
        directoryOverride = directory;
    }

    public static boolean isValidName(String name)
    {
        return name != null && NAME.matcher(name).matches();
    }

    public static String sanitize(String raw)
    {
        if (raw == null)
        {
            return null;
        }

        String clean = raw.trim().replaceAll("[^A-Za-z0-9_-]+", "_").replaceAll("^_+|_+$", "");

        if (clean.length() > 32)
        {
            clean = clean.substring(0, 32);
        }

        return isValidName(clean) ? clean : null;
    }

    private static Path file(String name)
    {
        if (!isValidName(name))
        {
            throw new IllegalArgumentException("Invalid character name '" + name + "' (1-32 chars: letters, digits, _ and -).");
        }

        return getDirectory().resolve(name + ".json");
    }

    private static Path find(String name)
    {
        if (!isValidName(name))
        {
            return null;
        }

        Path exact = file(name);

        if (Files.isRegularFile(exact))
        {
            return exact;
        }

        for (String stored : list())
        {
            if (stored.equalsIgnoreCase(name))
            {
                return file(stored);
            }
        }

        return null;
    }

    public static boolean exists(String name)
    {
        return find(name) != null;
    }

    public static List<String> list()
    {
        List<String> names = new ArrayList<>();
        Path directory = getDirectory();

        if (!Files.isDirectory(directory))
        {
            return names;
        }

        try (Stream<Path> files = Files.list(directory))
        {
            files.forEach((path) ->
            {
                String fileName = path.getFileName().toString();

                if (Files.isRegularFile(path) && fileName.toLowerCase(Locale.ROOT).endsWith(".json"))
                {
                    String name = fileName.substring(0, fileName.length() - 5);

                    if (isValidName(name)) names.add(name);
                }
            });
        }
        catch (IOException e)
        {
            BBSMod.LOGGER.warn("CineBar characters: could not list " + directory, e);
        }

        names.sort(String.CASE_INSENSITIVE_ORDER);

        return names;
    }

    public static void save(String name, Form form) throws IOException
    {
        if (form == null)
        {
            throw new IllegalArgumentException("There is no form to save.");
        }

        Path path = file(name);
        MapType data = FormUtils.toData(form);

        if (data == null)
        {
            throw new IllegalArgumentException("This form can't be saved.");
        }

        Files.createDirectories(path.getParent());
        Files.writeString(path, DataToString.toString(data, true), StandardCharsets.UTF_8);
    }

    public static String saveUnique(String base, Form form) throws IOException
    {
        if (form == null)
        {
            throw new IllegalArgumentException("There is no form to save.");
        }

        MapType data = FormUtils.toData(form);

        if (data == null)
        {
            throw new IllegalArgumentException("This form can't be saved.");
        }

        String serialized = DataToString.toString(data, true);

        for (int suffix = 1; suffix < 1000; suffix++)
        {
            String tail = suffix == 1 ? "" : "_" + suffix;
            String name = base.substring(0, Math.min(base.length(), 32 - tail.length())) + tail;
            MapType existing = exists(name) ? loadData(name) : null;

            if (!exists(name))
            {
                save(name, form);
                return name;
            }

            if (existing != null && DataToString.toString(existing, true).equals(serialized))
            {
                return name;
            }
        }

        throw new IOException("No free character name for '" + base + "'.");
    }

    public static MapType loadData(String name)
    {
        Path path = find(name);

        if (path == null)
        {
            return null;
        }

        try
        {
            return DataToString.mapFromString(Files.readString(path, StandardCharsets.UTF_8));
        }
        catch (IOException | RuntimeException e)
        {
            return null;
        }
    }

    public static Form loadForm(String name)
    {
        if (!isValidName(name))
        {
            throw new IllegalArgumentException("Invalid character name '" + name + "' (1-32 chars: letters, digits, _ and -).");
        }

        if (!exists(name))
        {
            throw new IllegalArgumentException("Character '" + name + "' is not saved. Saved: " + (list().isEmpty() ? "none" : String.join(", ", list())) + ".");
        }

        Form form = FormUtils.fromData(loadData(name));

        if (form == null)
        {
            throw new IllegalArgumentException("Character file '" + name + ".json' is damaged and could not be read.");
        }

        return form;
    }

    public static boolean delete(String name) throws IOException
    {
        Path path = find(name);

        return path != null && Files.deleteIfExists(path);
    }

    public static String specName(String spec)
    {
        if (spec == null)
        {
            return null;
        }

        String value = spec.trim();

        return value.regionMatches(true, 0, SPEC_PREFIX, 0, SPEC_PREFIX.length()) ? value.substring(SPEC_PREFIX.length()).trim() : null;
    }
}
