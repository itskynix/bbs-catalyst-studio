package mchorse.bbs_mod.film.dialogue;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.utils.OS;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class VoiceFiles
{
    public static final String FOLDER = "voice_match";
    public static final String MODEL = "ggml-large-v3-turbo-q5_0.bin";
    public static final String CLI = "whisper-cli.exe";

    private static final Item CPU = new Item(
        "https://github.com/ggml-org/whisper.cpp/releases/download/b5907/whisper-bin-x64.zip",
        "ecca07b277d943e9b9f4712856a144b857271a6b333104e511e1988e80db582b",
        9168428L,
        "cpu"
    );

    private static final Item GPU = new Item(
        "https://github.com/ggml-org/whisper.cpp/releases/download/b5907/whisper-bin-win-cuda-12.4.0-x64.zip",
        "34f872ce724ca1ff0a4afca481853e5ee74250f8cb22153e499f953562846039",
        735571214L,
        "cuda"
    );

    private static final Item WEIGHTS = new Item(
        "https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/" + MODEL,
        "394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2",
        574041195L,
        null
    );

    private static volatile boolean downloading;
    private static volatile boolean cancelled;
    private static volatile boolean failed;
    private static volatile long downloaded;
    private static volatile long total;

    private VoiceFiles()
    {}

    public static boolean isSupported()
    {
        String arch = System.getProperty("os.arch", "");

        return OS.CURRENT == OS.WINDOWS && (arch.equals("amd64") || arch.equals("x86_64"));
    }

    public static boolean useGpu()
    {
        return BBSSettings.audioVoiceGpu != null && BBSSettings.audioVoiceGpu.get();
    }

    public static File getFolder()
    {
        return BBSMod.getSettingsPath(FOLDER);
    }

    public static File getModel()
    {
        return new File(getFolder(), MODEL);
    }

    public static File getCli()
    {
        return new File(new File(getFolder(), (useGpu() ? GPU : CPU).folder), CLI);
    }

    public static File getCache()
    {
        return new File(getFolder(), "cache");
    }

    private static Item binaries()
    {
        return useGpu() ? GPU : CPU;
    }

    public static boolean isInstalled()
    {
        return binaries().isInstalled() && WEIGHTS.isInstalled();
    }

    public static long getMissingBytes()
    {
        return (binaries().isInstalled() ? 0L : binaries().size) + (WEIGHTS.isInstalled() ? 0L : WEIGHTS.size);
    }

    public static boolean isDownloading()
    {
        return downloading;
    }

    public static boolean hasFailed()
    {
        return failed;
    }

    public static long getDownloaded()
    {
        return downloaded;
    }

    public static long getTotal()
    {
        return total;
    }

    public static void cancel()
    {
        cancelled = true;
    }

    public static synchronized void install()
    {
        if (!isSupported() || downloading)
        {
            return;
        }

        downloading = true;
        cancelled = false;
        failed = false;
        downloaded = 0L;
        total = getMissingBytes();

        Item bin = binaries();
        Thread thread = new Thread(() -> run(bin), "BBS voice match download");

        thread.setDaemon(true);
        thread.start();
    }

    private static void run(Item bin)
    {
        try
        {
            Files.createDirectories(getFolder().toPath());

            if (getFolder().getUsableSpace() < total * 2L)
            {
                throw new IOException("Not enough disk space");
            }

            if (!bin.isInstalled())
            {
                install(bin);
            }

            if (!cancelled && !WEIGHTS.isInstalled())
            {
                install(WEIGHTS);
            }
        }
        catch (IOException | NoSuchAlgorithmException e)
        {
            failed = !cancelled;

            if (failed)
            {
                BBSMod.LOGGER.warn("Failed to download voice match files: " + e.getMessage());
            }
        }
        finally
        {
            downloading = false;
        }
    }

    private static void install(Item item) throws IOException, NoSuchAlgorithmException
    {
        File archive = new File(getFolder(), "download.part");

        try
        {
            if (!download(item.url, archive).equalsIgnoreCase(item.sha256))
            {
                throw new IOException("Checksum mismatch: " + item.url);
            }

            if (item.folder == null)
            {
                Files.move(archive.toPath(), getModel().toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            else
            {
                extract(archive, new File(getFolder(), item.folder));
            }
        }
        finally
        {
            archive.delete();
        }
    }

    private static String download(String url, File target) throws IOException, NoSuchAlgorithmException
    {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();

        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "BBS-CS");

        if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
        {
            throw new IOException("Server answered " + connection.getResponseCode() + ": " + url);
        }

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        try (InputStream in = connection.getInputStream(); OutputStream out = Files.newOutputStream(target.toPath()))
        {
            byte[] buffer = new byte[65536];
            int read;

            while ((read = in.read(buffer)) != -1)
            {
                if (cancelled)
                {
                    throw new IOException("Cancelled");
                }

                out.write(buffer, 0, read);
                digest.update(buffer, 0, read);
                downloaded += read;
            }
        }

        StringBuilder hex = new StringBuilder();

        for (byte b : digest.digest())
        {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16));
            hex.append(Character.forDigit(b & 0xF, 16));
        }

        return hex.toString();
    }

    private static void extract(File archive, File folder) throws IOException
    {
        boolean cli = false;

        Files.createDirectories(folder.toPath());

        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive.toPath())))
        {
            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null)
            {
                String path = entry.getName().replace('\\', '/');
                String name = path.substring(path.lastIndexOf('/') + 1);
                String lower = name.toLowerCase(Locale.ROOT);

                if (entry.isDirectory() || name.isEmpty() || !(lower.endsWith(".dll") || lower.equals(CLI)))
                {
                    continue;
                }

                File part = new File(folder, name + ".part");

                Files.copy(zip, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
                Files.move(part.toPath(), new File(folder, name).toPath(), StandardCopyOption.REPLACE_EXISTING);
                cli = cli || lower.equals(CLI);
            }
        }

        if (!cli)
        {
            throw new IOException("Archive is missing " + CLI);
        }
    }

    private static final class Item
    {
        private final String url;
        private final String sha256;
        private final long size;
        private final String folder;

        private Item(String url, String sha256, long size, String folder)
        {
            this.url = url;
            this.sha256 = sha256;
            this.size = size;
            this.folder = folder;
        }

        private boolean isInstalled()
        {
            if (this.folder == null)
            {
                return getModel().length() == this.size;
            }

            return new File(new File(getFolder(), this.folder), CLI).isFile();
        }
    }
}
