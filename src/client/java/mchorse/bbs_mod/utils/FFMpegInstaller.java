package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class FFMpegInstaller
{
    public static final String LOCAL_PATH = "ffmpeg/ffmpeg.exe";

    private static final String ARCHIVE_URL = "https://www.gyan.dev/ffmpeg/builds/ffmpeg-release-essentials.zip";
    private static final String CHECKSUM_URL = ARCHIVE_URL + ".sha256";

    private static volatile State state = State.IDLE;
    private static volatile boolean cancelled;
    private static volatile long downloaded;
    private static volatile long total;

    public static boolean isSupported()
    {
        return OS.CURRENT == OS.WINDOWS;
    }

    public static State getState()
    {
        return state;
    }

    public static boolean isBusy()
    {
        return state == State.DOWNLOADING || state == State.EXTRACTING;
    }

    public static long getDownloaded()
    {
        return downloaded;
    }

    public static long getTotal()
    {
        return total;
    }

    public static float getProgress()
    {
        return total <= 0L ? 0F : Math.min(1F, downloaded / (float) total);
    }

    public static void cancel()
    {
        cancelled = true;
    }

    public static synchronized void start()
    {
        if (!isSupported() || isBusy())
        {
            return;
        }

        state = State.DOWNLOADING;
        cancelled = false;
        downloaded = 0L;
        total = 0L;

        Thread thread = new Thread(FFMpegInstaller::install, "BBS ffmpeg download");

        thread.setDaemon(true);
        thread.start();
    }

    private static void install()
    {
        File target = BBSMod.getSettingsPath(LOCAL_PATH);
        File archive = new File(target.getParentFile(), "ffmpeg.zip.part");
        File binary = new File(target.getParentFile(), "ffmpeg.exe.part");

        try
        {
            Files.createDirectories(target.getParentFile().toPath());

            String expected = readChecksum();
            String actual = download(archive);

            if (!actual.equalsIgnoreCase(expected))
            {
                throw new IOException("FFmpeg archive checksum mismatch");
            }

            state = State.EXTRACTING;

            extract(archive, binary);
            Files.move(binary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            FFMpegUtils.resetCache();

            state = State.DONE;
        }
        catch (IOException | NoSuchAlgorithmException e)
        {
            state = cancelled ? State.IDLE : State.FAILED;

            if (!cancelled)
            {
                BBSMod.LOGGER.warn("Failed to download FFmpeg: " + e.getMessage());
            }
        }
        finally
        {
            archive.delete();
            binary.delete();
        }
    }

    private static HttpURLConnection open(String url) throws IOException
    {
        HttpURLConnection connection = (HttpURLConnection) new URL(url).openConnection();

        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("User-Agent", "BBS-CS");

        if (connection.getResponseCode() != HttpURLConnection.HTTP_OK)
        {
            throw new IOException("Server answered " + connection.getResponseCode());
        }

        return connection;
    }

    private static String readChecksum() throws IOException
    {
        try (InputStream stream = open(CHECKSUM_URL).getInputStream())
        {
            return new String(stream.readNBytes(64), StandardCharsets.US_ASCII);
        }
    }

    private static String download(File archive) throws IOException, NoSuchAlgorithmException
    {
        HttpURLConnection connection = open(ARCHIVE_URL);
        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        total = connection.getContentLengthLong();

        try (InputStream input = connection.getInputStream(); OutputStream output = Files.newOutputStream(archive.toPath()))
        {
            byte[] buffer = new byte[65536];

            for (int read = input.read(buffer); read != -1; read = input.read(buffer))
            {
                checkCancelled();
                output.write(buffer, 0, read);
                digest.update(buffer, 0, read);

                downloaded += read;
            }
        }

        StringBuilder hex = new StringBuilder();

        for (byte value : digest.digest())
        {
            hex.append(String.format("%02x", value & 0xFF));
        }

        return hex.toString();
    }

    private static void extract(File archive, File binary) throws IOException
    {
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive.toPath())))
        {
            for (ZipEntry entry = zip.getNextEntry(); entry != null; entry = zip.getNextEntry())
            {
                checkCancelled();

                if (!entry.isDirectory() && entry.getName().endsWith("/bin/ffmpeg.exe"))
                {
                    Files.copy(zip, binary.toPath(), StandardCopyOption.REPLACE_EXISTING);

                    return;
                }
            }
        }

        throw new IOException("ffmpeg.exe is missing from the archive");
    }

    private static void checkCancelled() throws IOException
    {
        if (cancelled)
        {
            throw new IOException("Cancelled");
        }
    }

    public enum State
    {
        IDLE, DOWNLOADING, EXTRACTING, DONE, FAILED
    }
}
