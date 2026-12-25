package mchorse.bbs_mod.camera.export;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Locale;

public class ExportFiles
{
    public static String audioExtension(AudioCodec codec)
    {
        if (codec == AudioCodec.AAC)
        {
            return ".m4a";
        }

        if (codec == AudioCodec.MP3)
        {
            return ".mp3";
        }

        return codec == AudioCodec.OPUS ? ".opus" : ".wav";
    }

    public static boolean isAudioOnly(VideoExportProfile profile)
    {
        return profile != null && !profile.isExportVideo() && profile.isExportAudio();
    }

    public static File target(File folder, String name, VideoExportProfile profile)
    {
        if (isAudioOnly(profile))
        {
            return new File(folder, name + audioExtension(profile.getAudioCodec()));
        }

        return new File(folder, profile.getFormat().getOutputPattern(name));
    }

    public static File findExisting(File folder, String name, VideoExportProfile profile)
    {
        if (profile != null && (isAudioOnly(profile) || !profile.getFormat().isImageSequence()))
        {
            File target = target(folder, name, profile);

            return target.exists() ? target : null;
        }

        File base = new File(folder, name);
        File[] files = base.getParentFile() == null ? null : base.getParentFile().listFiles();

        if (files == null)
        {
            return null;
        }

        String start = base.getName().toLowerCase(Locale.ROOT);

        for (File file : files)
        {
            String fileName = file.getName().toLowerCase(Locale.ROOT);

            if (!file.isFile() || !fileName.startsWith(start))
            {
                continue;
            }

            String rest = fileName.substring(start.length());

            if (profile == null ? rest.startsWith(".") && !isArtifact(rest.substring(1)) : rest.matches("_\\d{5,}\\.png"))
            {
                return file;
            }
        }

        return null;
    }

    public static String uniqueName(File folder, String name, VideoExportProfile profile)
    {
        String candidate = name;

        for (int i = 1; findExisting(folder, candidate, profile) != null; i++)
        {
            candidate = name + " (" + i + ")";
        }

        return candidate;
    }

    public static boolean isArtifact(String rest)
    {
        String lower = rest.toLowerCase(Locale.ROOT);

        return lower.equals("wav") || lower.equals("log") || lower.endsWith(".log") || lower.startsWith("tmp.") || lower.startsWith("mux.");
    }

    public static boolean replace(File fresh, File target)
    {
        if (fresh == null || !fresh.isFile() || fresh.length() == 0L)
        {
            return false;
        }

        try
        {
            Files.move(fresh.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);

            return true;
        }
        catch (IOException e)
        {
            e.printStackTrace();

            return false;
        }
    }
}
