package mchorse.bbs_mod.cinebar;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class CineStyleLibrary
{
    private static final List<String> EXTENSIONS = List.of(".txt", ".json");

    private final Path directory;

    public CineStyleLibrary(Path directory)
    {
        this.directory = directory.toAbsolutePath().normalize();
    }

    public static CineStyleLibrary createDefault()
    {
        Path local = Path.of("animasyonlar").toAbsolutePath().normalize();
        Path directory = Files.isDirectory(local)
            ? local
            : FabricLoader.getInstance().getConfigDir().resolve("bbs").resolve("cine_styles");

        return new CineStyleLibrary(directory);
    }

    public Path getDirectory()
    {
        return this.directory;
    }

    public List<StyleSample> listSamples() throws IOException
    {
        if (!Files.exists(this.directory))
        {
            return List.of();
        }
        if (!Files.isDirectory(this.directory))
        {
            throw new IOException("Style library path is not a directory: " + this.directory);
        }

        List<StyleSample> samples = new ArrayList<>();
        try (var files = Files.list(this.directory))
        {
            for (Path path : files.filter(Files::isRegularFile).filter(CineStyleLibrary::supported).sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT))).toList())
            {
                samples.add(new StyleSample(path.getFileName().toString(), extension(path), Files.readString(path, StandardCharsets.UTF_8), path));
            }
        }

        return List.copyOf(samples);
    }

    public StyleSample addText(String fileName, String content) throws IOException
    {
        Path destination = resolveName(fileName);
        Files.createDirectories(this.directory);
        Files.writeString(destination, content == null ? "" : content, StandardCharsets.UTF_8);

        return new StyleSample(destination.getFileName().toString(), extension(destination), Files.readString(destination, StandardCharsets.UTF_8), destination);
    }

    public StyleSample importFile(Path source, String fileName) throws IOException
    {
        if (source == null || !Files.isRegularFile(source) || !supported(source))
        {
            throw new IOException("Style reference must be an existing .txt or .json file.");
        }

        Path destination = resolveName(fileName == null || fileName.isBlank() ? source.getFileName().toString() : fileName);
        Files.createDirectories(this.directory);
        Files.copy(source, destination, StandardCopyOption.REPLACE_EXISTING);

        return new StyleSample(destination.getFileName().toString(), extension(destination), Files.readString(destination, StandardCharsets.UTF_8), destination);
    }

    public boolean delete(String fileName) throws IOException
    {
        Path file = resolveName(fileName);
        if (!Files.exists(file))
        {
            return false;
        }
        if (!Files.isRegularFile(file))
        {
            throw new IOException("Only regular style files can be removed.");
        }
        return Files.deleteIfExists(file);
    }

    private Path resolveName(String fileName) throws IOException
    {
        if (fileName == null || fileName.isBlank())
        {
            throw new IOException("A style file name is required.");
        }

        Path name = Path.of(fileName);
        if (name.isAbsolute() || name.getNameCount() != 1 || fileName.contains("/") || fileName.contains("\\"))
        {
            throw new IOException("Style file name must not include a path.");
        }

        Path destination = this.directory.resolve(name).normalize();
        if (!destination.getParent().equals(this.directory) || !supported(destination))
        {
            throw new IOException("Style files must be .txt or .json files directly inside the library.");
        }

        return destination;
    }

    private static boolean supported(Path path)
    {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return EXTENSIONS.stream().anyMatch(name::endsWith);
    }

    private static String extension(Path path)
    {
        String name = path.getFileName().toString();
        return name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    public record StyleSample(String name, String extension, String content, Path path)
    {}
}
