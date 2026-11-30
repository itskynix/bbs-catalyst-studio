package mchorse.bbs_mod.physics.engine;

import mchorse.bbs_mod.physics.BBSPhysics;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

final class JoltNatives
{
    private JoltNatives()
    {}

    static void load() throws IOException
    {
        String directory = directory();
        String name = name();
        String resource = directory + "/com/github/stephengold/" + name;
        byte[] library = read(resource);

        Path file = extract(library, hash(library) + "-" + name);

        System.load(file.toAbsolutePath().toString());

        BBSPhysics.LOGGER.info("Loaded the Jolt native library for {} from {}.", directory, file);
    }

    private static String directory()
    {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String architecture = System.getProperty("os.arch", "").toLowerCase(Locale.ROOT);
        String system;

        if (os.contains("win"))
        {
            system = "windows";
        }
        else if (os.contains("mac") || os.contains("darwin"))
        {
            system = "osx";
        }
        else if (os.contains("nux") || os.contains("nix"))
        {
            system = "linux";
        }
        else
        {
            throw new UnsupportedOperationException("There is no Jolt library for the \"" + os + "\" system.");
        }

        String cpu = switch (architecture)
        {
            case "amd64", "x86_64", "x86-64" -> "x86-64";
            case "aarch64", "arm64" -> "aarch64";
            default -> throw new UnsupportedOperationException("There is no Jolt library for the \"" + architecture + "\" architecture.");
        };

        return system + "/" + cpu;
    }

    private static String name()
    {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);

        if (os.contains("win"))
        {
            return "joltjni.dll";
        }

        return os.contains("mac") || os.contains("darwin") ? "libjoltjni.dylib" : "libjoltjni.so";
    }

    private static byte[] read(String resource) throws IOException
    {
        try (InputStream stream = JoltNatives.class.getClassLoader().getResourceAsStream(resource))
        {
            if (stream == null)
            {
                throw new IOException("The Jolt library \"" + resource + "\" is missing from the addon.");
            }

            return stream.readAllBytes();
        }
    }

    private static Path extract(byte[] library, String name) throws IOException
    {
        Path directory = FabricLoader.getInstance().getGameDir().resolve("bbs_cs").resolve("natives");
        Path file = directory.resolve(name);

        if (Files.isRegularFile(file) && Files.size(file) == library.length)
        {
            return file;
        }

        Files.createDirectories(directory);

        Path partial = Files.createTempFile(directory, name, ".part");

        try
        {
            Files.write(partial, library);
            Files.move(partial, file, StandardCopyOption.REPLACE_EXISTING);
        }
        catch (IOException e)
        {
            if (!Files.isRegularFile(file) || Files.size(file) != library.length)
            {
                throw e;
            }
        }
        finally
        {
            Files.deleteIfExists(partial);
        }

        return file;
    }

    private static String hash(byte[] library)
    {
        try
        {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(library);
            byte[] head = new byte[8];

            System.arraycopy(digest, 0, head, 0, head.length);

            return HexFormat.of().formatHex(head);
        }
        catch (NoSuchAlgorithmException e)
        {
            throw new IllegalStateException("SHA-256 is missing from this Java runtime.", e);
        }
    }
}
