package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class VideoMuxer
{
    public static File mux(File video, File audio, String movieName)
    {
        File folder = video.getParentFile();
        if (folder != null && !folder.exists())
        {
            if (!folder.mkdirs() && !folder.exists())
            {
                System.err.println("[VideoMuxer] Warning: Failed to create folder: " + folder.getAbsolutePath());
            }
        }
        String tempName = movieName + ".tmp";

        try
        {
            List<String> args = new ArrayList<>();

            args.add(FFMpegUtils.getFFMPEG().replace("\"", "").trim());

            for (String arg : BBSSettings.videoArgumentsMux.get().split(" "))
            {
                if (arg.isEmpty())
                {
                    continue;
                }

                arg = arg.replace("%VIDEO%", video.getName());
                arg = arg.replace("%AUDIO_TRACK%", audio.getName());
                arg = arg.replace("%NAME%", tempName);

                args.add(arg.replace("\"", "").trim());
            }

            System.out.println("Muxing audio with following arguments: " + args);

            File workDir = folder != null && folder.exists() && folder.isDirectory() ? folder.getAbsoluteFile() : BBSMod.getGameFolder();
            ProcessBuilder builder = new ProcessBuilder(args);
            File log = new File(workDir, movieName + ".mux.log");

            if (!BBSSettings.videoEncoderLog.get())
            {
                log = BBSMod.getSettingsPath("video.log");
            }

            File logParent = log.getParentFile();
            if (logParent != null && !logParent.exists())
            {
                if (!logParent.mkdirs() && !logParent.exists())
                {
                    System.err.println("[VideoMuxer] Warning: Failed to create log directory: " + logParent.getAbsolutePath());
                }
            }

            builder.directory(workDir);
            builder.redirectErrorStream(true);
            builder.redirectOutput(log);

            Process process = builder.start();

            process.getOutputStream().close();

            if (!process.waitFor(10, TimeUnit.MINUTES))
            {
                process.destroy();
                deleteTemp(folder, tempName);

                return null;
            }

            File merged = findTemp(folder, tempName);

            if (process.exitValue() != 0 || merged == null)
            {
                deleteTemp(folder, tempName);

                return null;
            }

            String extension = merged.getName().substring(tempName.length());
            File result = new File(folder, movieName + extension);

            if (video.exists() && !video.delete())
            {
                return merged;
            }

            return merged.renameTo(result) ? result : merged;
        }
        catch (Exception e)
        {
            e.printStackTrace();

            return null;
        }
    }

    private static File findTemp(File folder, String tempName)
    {
        File[] files = folder.listFiles();

        if (files == null)
        {
            return null;
        }

        String prefix = tempName + ".";

        for (File file : files)
        {
            if (file.isFile() && file.getName().startsWith(prefix))
            {
                return file;
            }
        }

        return null;
    }

    private static void deleteTemp(File folder, String tempName)
    {
        File temp = findTemp(folder, tempName);

        if (temp != null)
        {
            temp.delete();
        }
    }
}
