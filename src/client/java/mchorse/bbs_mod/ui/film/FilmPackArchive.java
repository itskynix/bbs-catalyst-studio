package mchorse.bbs_mod.ui.film;

import mchorse.bbs_mod.data.migration.SaveVersion;
import mchorse.bbs_mod.data.storage.DataStorage;
import mchorse.bbs_mod.data.types.BaseType;
import mchorse.bbs_mod.data.types.MapType;
import mchorse.bbs_mod.utils.manager.storage.CompressedDataStorage;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.zip.CRC32;
import java.util.zip.CheckedInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

final class FilmPackArchive
{
    static final String EXTENSION = ".bbsfilm";
    private static final String MANIFEST = "manifest.properties";
    private static final String FILM = "film.bbs";
    private static final String ASSETS = "assets/";
    private static final int VERSION = 1;
    private static final int MAX_ENTRIES = 2048;
    private static final int MAX_FILM_BYTES = 32 * 1024 * 1024;
    private static final long MAX_ASSET_BYTES = 128L * 1024 * 1024;
    private static final long MAX_TOTAL_BYTES = 512L * 1024 * 1024;
    private static final Set<String> IMAGES = Set.of("png", "jpg", "jpeg", "gif", "webp", "tga");
    private static final Set<String> AUDIO = Set.of("ogg", "wav", "mp3", "flac");
    private static final Set<String> MODEL = Set.of("json", "bobj", "obj", "mtl", "vox", "jem", "jpm", "bbmodel");

    static boolean supportedAsset(String path)
    {
        String[] parts = path.split("/", -1);

        if (path.length() > 512 || parts.length < 2 || parts.length > 16)
        {
            return false;
        }

        for (String part : parts)
        {
            if (!validComponent(part))
            {
                return false;
            }
        }

        String name = parts[parts.length - 1];
        String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);

        return switch (parts[0])
        {
            case "textures" -> IMAGES.contains(extension);
            case "audio", "sounds" -> AUDIO.contains(extension);
            case "models" -> parts.length >= 3 && (MODEL.contains(extension) || IMAGES.contains(extension));
            default -> false;
        };
    }

    private static boolean validComponent(String part)
    {
        return !part.isBlank() && !part.startsWith(".") && !part.endsWith(".") && !part.endsWith(" ")
            && !part.matches(".*[\\\\:\\x00-\\x1f<>|\"?*].*")
            && !part.matches("(?i)(con|prn|aux|nul|com[1-9¹²³]|lpt[1-9¹²³])(?:\\..*)?");
    }

    static Path exportPack(Path folder, String name, MapType film, Map<String, Path> assets, int omitted) throws IOException
    {
        if (assets.size() > MAX_ENTRIES - 2)
        {
            throw new IOException("Too many assets in the film pack");
        }

        Path temporary = Files.createTempFile(folder, ".film-pack-", ".tmp");

        try
        {
            SaveVersion.stamp(film);

            ByteArrayOutputStream data = new ByteArrayOutputStream();
            Properties manifest = new Properties();

            DataStorage.writeToStream(data, film);
            manifest.setProperty("version", String.valueOf(VERSION));
            manifest.setProperty("name", name);
            manifest.setProperty("omitted", String.valueOf(omitted));

            try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary)))
            {
                zip.putNextEntry(new ZipEntry(MANIFEST));
                manifest.store(zip, null);
                zip.closeEntry();
                zip.putNextEntry(new ZipEntry(FILM));
                copy(new ByteArrayInputStream(data.toByteArray()), zip, MAX_FILM_BYTES);
                zip.closeEntry();

                long remaining = MAX_TOTAL_BYTES;
                Set<String> names = new HashSet<>();

                for (Map.Entry<String, Path> asset : assets.entrySet())
                {
                    String path = asset.getKey();

                    if (!supportedAsset(path) || !names.add(path.toLowerCase(Locale.ROOT)))
                    {
                        throw new IOException("Invalid or duplicate asset path: " + path);
                    }

                    zip.putNextEntry(new ZipEntry(ASSETS + path));

                    try (InputStream input = Files.newInputStream(asset.getValue()))
                    {
                        remaining -= copy(input, zip, Math.min(remaining, MAX_ASSET_BYTES));
                    }

                    zip.closeEntry();
                }
            }

            return moveToAvailableName(temporary, folder, name, EXTENSION);
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    static synchronized Imported importPack(Path archive, Path filmsFolder, Path assetsFolder) throws IOException
    {
        Path staging = Files.createTempDirectory("bbs-film-pack-");
        List<Path> staged = new ArrayList<>();
        List<Path> installed = new ArrayList<>();
        List<Path> directories = new ArrayList<>();
        staged.add(staging);

        try
        {
            Path assetRoot = assetsFolder.toRealPath();
            Path filmRoot = filmsFolder.toRealPath();
            Prepared pack = stagePack(archive, staging, staged, assetRoot);
            Path ready = Files.createTempFile(filmRoot, ".film-pack-", ".tmp");

            staged.add(ready);
            new CompressedDataStorage().save(ready.toFile(), pack.film());

            for (Asset asset : pack.assets())
            {
                install(asset, assetRoot, installed, directories);
            }

            Path result = moveToAvailableName(ready, filmRoot, pack.name(), ".dat");
            String fileName = result.getFileName().toString();

            return new Imported(fileName.substring(0, fileName.length() - 4), pack.omitted());
        }
        catch (IOException | RuntimeException e)
        {
            clean(installed, e);
            clean(directories, e);

            throw e;
        }
        finally
        {
            clean(staged, null);
        }
    }

    private static Prepared stagePack(Path archive, Path staging, List<Path> staged, Path assetsRoot) throws IOException
    {
        try (ZipFile zip = new ZipFile(archive.toFile()))
        {
            if (zip.size() < 2 || zip.size() > MAX_ENTRIES)
            {
                throw new IOException("Invalid film pack entry count");
            }

            Properties manifest = new Properties();
            manifest.load(new ByteArrayInputStream(read(zip, MANIFEST, 8192)));

            if (!String.valueOf(VERSION).equals(manifest.getProperty("version")))
            {
                throw new Failure(Problem.VERSION, "");
            }

            MapType film = readFilm(read(zip, FILM, MAX_FILM_BYTES));
            int omitted = Integer.parseInt(manifest.getProperty("omitted", "0"));

            if (omitted < 0)
            {
                throw new IOException("Invalid omitted asset count");
            }

            return new Prepared(manifest.getProperty("name", "Film"), film, stageAssets(zip, staging, staged, assetsRoot), omitted);
        }
    }

    private static List<Asset> stageAssets(ZipFile zip, Path staging, List<Path> staged, Path root) throws IOException
    {
        List<Asset> assets = new ArrayList<>();
        Set<String> names = new HashSet<>();
        long remaining = MAX_TOTAL_BYTES;

        for (ZipEntry entry : zip.stream().toList())
        {
            String name = entry.getName();

            if (!names.add(name.toLowerCase(Locale.ROOT)) || entry.isDirectory())
            {
                throw new IOException("Invalid or duplicate entry: " + name);
            }

            if (name.equals(MANIFEST) || name.equals(FILM))
            {
                continue;
            }

            if (!name.startsWith(ASSETS) || !supportedAsset(name.substring(ASSETS.length())))
            {
                throw new IOException("Unsupported film pack entry: " + name);
            }

            String path = name.substring(ASSETS.length());
            Path original = Files.createTempFile(staging, "asset-", ".tmp");
            Path target = root.resolve(path);

            staged.add(original);

            try (InputStream input = zip.getInputStream(entry); OutputStream output = Files.newOutputStream(original))
            {
                remaining -= copyEntry(entry, input, output, Math.min(remaining, MAX_ASSET_BYTES));
            }

            checkTarget(root, target, original, path);
            assets.add(new Asset(path, original, target));
        }

        return assets;
    }

    private static void checkTarget(Path root, Path target, Path original, String path) throws IOException
    {
        for (Path parent = target.getParent(); !parent.equals(root); parent = parent.getParent())
        {
            if (Files.exists(parent, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(parent, LinkOption.NOFOLLOW_LINKS))
            {
                throw new Failure(Problem.CONFLICT, path);
            }
        }

        if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)
            && (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) || Files.mismatch(original, target) != -1))
        {
            throw new Failure(Problem.CONFLICT, path);
        }
    }

    private static void install(Asset asset, Path root, List<Path> installed, List<Path> directories) throws IOException
    {
        checkTarget(root, asset.target(), asset.staged(), asset.name());

        if (Files.exists(asset.target(), LinkOption.NOFOLLOW_LINKS))
        {
            return;
        }

        Path parent = root;

        for (Path part : root.relativize(asset.target().getParent()))
        {
            parent = parent.resolve(part);

            if (!Files.exists(parent, LinkOption.NOFOLLOW_LINKS))
            {
                Files.createDirectory(parent);
                directories.add(parent);
            }
        }

        Path temporary = Files.createTempFile(parent, ".film-pack-", ".tmp");

        try
        {
            Files.copy(asset.staged(), temporary, StandardCopyOption.REPLACE_EXISTING);
            Files.move(temporary, asset.target());
            installed.add(asset.target());
        }
        finally
        {
            Files.deleteIfExists(temporary);
        }
    }

    private static MapType readFilm(byte[] bytes) throws IOException
    {
        BaseType value;

        try (InputStream input = new ByteArrayInputStream(bytes))
        {
            InputStream strict = new InputStream()
            {
                @Override
                public int read() throws IOException
                {
                    int value = input.read();

                    if (value < 0)
                    {
                        throw new EOFException();
                    }

                    return value;
                }

                @Override
                public int read(byte[] data, int offset, int length) throws IOException
                {
                    int size = input.read(data, offset, length);

                    if (size < 0)
                    {
                        throw new EOFException();
                    }

                    return size;
                }
            };

            value = DataStorage.readFromStream(strict);

            if (input.available() != 0)
            {
                throw new IOException("Unexpected film data after payload");
            }
        }

        if (!(value instanceof MapType film) || !film.has("camera", BaseType.TYPE_LIST) || !film.has("replays", BaseType.TYPE_LIST))
        {
            throw new IOException("Invalid film data");
        }

        if (SaveVersion.read(film) != SaveVersion.CURRENT)
        {
            throw new Failure(Problem.VERSION, "");
        }

        return film;
    }

    private static byte[] read(ZipFile zip, String name, int limit) throws IOException
    {
        ZipEntry entry = zip.getEntry(name);

        if (entry == null || entry.getSize() > limit)
        {
            throw new IOException("Missing or oversized file: " + name);
        }

        ByteArrayOutputStream data = new ByteArrayOutputStream();

        try (InputStream input = zip.getInputStream(entry))
        {
            copyEntry(entry, input, data, limit);
        }

        return data.toByteArray();
    }

    private static long copyEntry(ZipEntry entry, InputStream source, OutputStream target, long limit) throws IOException
    {
        CheckedInputStream checked = new CheckedInputStream(source, new CRC32());
        long size = copy(checked, target, limit);

        if (size != entry.getSize() || checked.getChecksum().getValue() != entry.getCrc())
        {
            throw new IOException("Damaged film pack entry: " + entry.getName());
        }

        return size;
    }

    private static long copy(InputStream source, OutputStream target, long limit) throws IOException
    {
        byte[] buffer = new byte[8192];
        long size = 0;
        int read;

        while ((read = source.read(buffer)) != -1)
        {
            size += read;

            if (size > limit)
            {
                throw new IOException("Film pack size limit exceeded");
            }

            target.write(buffer, 0, read);
        }

        return size;
    }

    private static Path moveToAvailableName(Path file, Path folder, String name, String extension) throws IOException
    {
        String base = name.replaceAll("[/\\\\:\\x00-\\x1f<>|\"?*]", "_").strip();

        if (base.length() > 80)
        {
            base = base.substring(0, 80).strip();
        }

        if (!validComponent(base))
        {
            base = "Film";
        }

        for (int i = 1; i <= 10000; i++)
        {
            String candidate = i == 1 ? base : base + " " + i;
            Path target = folder.resolve(candidate + extension);

            if (Files.exists(folder.resolve(candidate), LinkOption.NOFOLLOW_LINKS))
            {
                continue;
            }

            try
            {
                return Files.move(file, target);
            }
            catch (FileAlreadyExistsException e)
            {
                if (i == 10000)
                {
                    throw e;
                }
            }
        }

        throw new IOException("No available film pack name");
    }

    private static void clean(List<Path> paths, Throwable failure)
    {
        for (int i = paths.size() - 1; i >= 0; i--)
        {
            try
            {
                Files.deleteIfExists(paths.get(i));
            }
            catch (IOException e)
            {
                if (failure != null)
                {
                    failure.addSuppressed(e);
                }
                else
                {
                    System.getLogger(FilmPackArchive.class.getName()).log(System.Logger.Level.WARNING, "Film pack cleanup failed", e);
                }
            }
        }
    }

    enum Problem
    {
        VERSION, CONFLICT
    }

    static final class Failure extends IOException
    {
        final Problem problem;
        final String asset;

        Failure(Problem problem, String asset)
        {
            super(problem + ": " + asset);
            this.problem = problem;
            this.asset = asset;
        }
    }

    private record Asset(String name, Path staged, Path target)
    {}

    private record Prepared(String name, MapType film, List<Asset> assets, int omitted)
    {}

    record Imported(String name, int omitted)
    {}
}
