package mchorse.bbs_mod.videodance;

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
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public class DanceFiles
{
    public static final String FOLDER = "video_dance";

    public static final String DETECTOR = "yolox_m.onnx";
    public static final String POSE = "rtmw3d_x.onnx";
    public static final String DEPTH = "depth-anything-v2-small.onnx";
    public static final String RUNTIME = "onnxruntime.dll";

    private static final String BRIDGE = "onnxruntime4j_jni.dll";
    private static final String BRIDGE_RESOURCE = "/ai/onnxruntime/native/win-x64/" + BRIDGE;

    private static final Item[] ITEMS = {
        new Item(
            "https://api.nuget.org/v3-flatcontainer/microsoft.ml.onnxruntime.directml/1.24.4/microsoft.ml.onnxruntime.directml.1.24.4.nupkg",
            "57e9f11b73437bef7a309496135d4c1f96b1a8e9ddba60013fa27bfc1d788681",
            12458649L,
            Map.of(
                "runtimes/win-x64/native/onnxruntime.dll", RUNTIME,
                "runtimes/win-x64/native/onnxruntime_providers_shared.dll", "onnxruntime_providers_shared.dll"
            )
        ),
        new Item(
            "https://api.nuget.org/v3-flatcontainer/microsoft.ai.directml/1.15.4/microsoft.ai.directml.1.15.4.nupkg",
            "4e7cb7ddce8cf837a7a75dc029209b520ca0101470fcdf275c1f49736a3615b9",
            202292617L,
            Map.of(
                "bin/x64-win/DirectML.dll", "DirectML.dll",
                "LICENSE.txt", "DirectML-LICENSE.txt"
            )
        ),
        new Item(
            "https://github.com/Megvii-BaseDetection/YOLOX/releases/download/0.1.1rc0/yolox_m.onnx",
            "21ff6cfdeb53b013bac2249599e55f00bff3cfdfdab37ed7a4620818c1d15b3f",
            101259744L,
            DETECTOR
        ),
        new Item(
            "https://huggingface.co/Soykaf/RTMW3D-x/resolve/a4f0d54c52ee44ee4e1dda1936d714490c6234d2/onnx/rtmw3d-x_8xb64_cocktail14-384x288-b0a0eab7_20240626.onnx",
            "4a289c0e99d47eb595e99679d9d4a2d1def1b4241f9adcbafba44b9ff585ebcd",
            369330857L,
            POSE
        )
    };

    private static final Item MAP = new Item(
        "https://huggingface.co/onnx-community/depth-anything-v2-small/resolve/main/onnx/model.onnx",
        "afb6a5c28f3b6bf1618c6e43f02073ef9dfdc70e937502d51603e57b0a1df10c",
        99060839L,
        DEPTH
    );

    private static volatile boolean downloading;
    private static volatile boolean cancelled;
    private static volatile boolean failed;
    private static volatile long downloaded;
    private static volatile long total;

    public static boolean isSupported()
    {
        String arch = System.getProperty("os.arch", "");

        return OS.CURRENT == OS.WINDOWS && (arch.equals("amd64") || arch.equals("x86_64"));
    }

    public static File getFile(String name)
    {
        return new File(getFolder(), name);
    }

    public static File getFolder()
    {
        return BBSMod.getSettingsPath(FOLDER);
    }

    public static boolean useDepth()
    {
        return BBSSettings.danceAdvancedDepth != null && BBSSettings.danceAdvancedDepth.get()
            && BBSSettings.danceDepthMap != null && BBSSettings.danceDepthMap.get();
    }

    public static boolean isInstalled()
    {
        for (Item item : ITEMS)
        {
            if (!item.isInstalled())
            {
                return false;
            }
        }

        return !useDepth() || MAP.isInstalled();
    }

    public static long getMissingBytes()
    {
        long bytes = 0L;

        for (Item item : ITEMS)
        {
            if (!item.isInstalled())
            {
                bytes += item.size;
            }
        }

        return bytes + (useDepth() && !MAP.isInstalled() ? MAP.size : 0L);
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

        boolean depth = useDepth();
        Thread thread = new Thread(() -> run(depth), "BBS video dance download");

        thread.setDaemon(true);
        thread.start();
    }

    public static void copyBridge() throws IOException
    {
        File target = getFile(BRIDGE);

        try (InputStream stream = DanceFiles.class.getResourceAsStream(BRIDGE_RESOURCE))
        {
            if (stream == null)
            {
                throw new IOException("ONNX Runtime bridge is missing from the mod");
            }

            byte[] bytes = stream.readAllBytes();

            if (target.isFile() && target.length() == bytes.length)
            {
                return;
            }

            Files.createDirectories(target.getParentFile().toPath());
            Files.write(target.toPath(), bytes);
        }
    }

    private static void run(boolean depth)
    {
        long missing = total;

        try
        {
            Files.createDirectories(getFolder().toPath());

            if (getFolder().getUsableSpace() < missing * 2L)
            {
                throw new IOException("Not enough disk space");
            }

            for (Item item : ITEMS)
            {
                if (!item.isInstalled())
                {
                    install(item);
                }
            }

            if (depth && !cancelled && !MAP.isInstalled())
            {
                install(MAP);
            }
        }
        catch (IOException | NoSuchAlgorithmException e)
        {
            failed = !cancelled;

            if (failed)
            {
                BBSMod.LOGGER.warn("Failed to download video dance files: " + e.getMessage());
            }
        }
        finally
        {
            downloading = false;
        }
    }

    private static void install(Item item) throws IOException, NoSuchAlgorithmException
    {
        File archive = getFile("download.part");

        try
        {
            if (!download(item.url, archive).equalsIgnoreCase(item.sha256))
            {
                throw new IOException("Checksum mismatch: " + item.url);
            }

            if (item.entries == null)
            {
                Files.move(archive.toPath(), getFile(item.file).toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            else
            {
                extract(archive, item.entries);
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

    private static void extract(File archive, Map<String, String> entries) throws IOException
    {
        int found = 0;

        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive.toPath())))
        {
            ZipEntry entry;

            while ((entry = zip.getNextEntry()) != null)
            {
                String name = entries.get(entry.getName());

                if (name == null)
                {
                    continue;
                }

                File part = getFile(name + ".part");

                Files.copy(zip, part.toPath(), StandardCopyOption.REPLACE_EXISTING);
                Files.move(part.toPath(), getFile(name).toPath(), StandardCopyOption.REPLACE_EXISTING);
                found += 1;
            }
        }

        if (found != entries.size())
        {
            throw new IOException("Archive is missing expected files");
        }
    }

    private static class Item
    {
        private final String url;
        private final String sha256;
        private final long size;
        private final String file;
        private final Map<String, String> entries;

        public Item(String url, String sha256, long size, String file)
        {
            this.url = url;
            this.sha256 = sha256;
            this.size = size;
            this.file = file;
            this.entries = null;
        }

        public Item(String url, String sha256, long size, Map<String, String> entries)
        {
            this.url = url;
            this.sha256 = sha256;
            this.size = size;
            this.file = null;
            this.entries = entries;
        }

        public boolean isInstalled()
        {
            if (this.entries == null)
            {
                return getFile(this.file).length() == this.size;
            }

            for (String name : this.entries.values())
            {
                if (!getFile(name).isFile())
                {
                    return false;
                }
            }

            return true;
        }
    }
}
