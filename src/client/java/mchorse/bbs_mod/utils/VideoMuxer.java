package mchorse.bbs_mod.utils;

import mchorse.bbs_mod.BBSMod;
import mchorse.bbs_mod.BBSSettings;
import mchorse.bbs_mod.camera.export.AudioCodec;
import mchorse.bbs_mod.camera.export.VideoExportProfile;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class VideoMuxer
{
    public static File mux(File video, File audio, String movieName)
    {
        movieName = new File(movieName).getName();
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

    public static File muxTracks(File video, List<File> audios, List<String> titles, String movieName, VideoExportProfile profile)
    {
        movieName = new File(movieName).getName();
        File folder = video.getParentFile();
        String name = video.getName();
        int dot = name.lastIndexOf('.');
        String extension = dot >= 0 ? name.substring(dot) : ".mp4";
        String lower = extension.toLowerCase();
        String tempName = movieName + ".mux";
        File merged = new File(folder, tempName + extension);

        if (audios.isEmpty() || lower.equals(".gif") || lower.equals(".png"))
        {
            return null;
        }

        try
        {
            List<String> args = new ArrayList<>();

            args.add(FFMpegUtils.getFFMPEG().replace("\"", "").trim());
            args.add("-y");
            args.add("-i");
            args.add(video.getAbsolutePath());

            for (File audio : audios)
            {
                args.add("-i");
                args.add(audio.getAbsolutePath());
            }

            args.add("-map");
            args.add("0:v:0");

            for (int i = 0; i < audios.size(); i++)
            {
                args.add("-map");
                args.add((i + 1) + ":a:0");
            }

            args.add("-c:v");
            args.add("copy");
            args.addAll(audioCodecArgs(profile, lower));

            for (int i = 0; i < audios.size(); i++)
            {
                if (i < titles.size())
                {
                    args.add("-metadata:s:a:" + i);
                    args.add("title=" + titles.get(i));
                }

                args.add("-disposition:a:" + i);
                args.add(i == 0 ? "default" : "0");
            }

            args.add("-shortest");
            args.add(merged.getAbsolutePath());

            System.out.println("Muxing audio tracks with following arguments: " + args);

            File log = BBSSettings.videoEncoderLog.get() ? new File(folder, movieName + ".mux.log") : BBSMod.getSettingsPath("video.log");
            ProcessBuilder builder = new ProcessBuilder(args);

            builder.directory(folder);
            builder.redirectErrorStream(true);
            builder.redirectOutput(log);

            Process process = builder.start();

            process.getOutputStream().close();

            if (!process.waitFor(10, TimeUnit.MINUTES))
            {
                process.destroy();
                merged.delete();

                return null;
            }

            if (process.exitValue() != 0 || !merged.isFile())
            {
                merged.delete();

                return null;
            }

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
            merged.delete();

            return null;
        }
    }

    private static List<String> audioCodecArgs(VideoExportProfile profile, String extension)
    {
        List<String> args = new ArrayList<>();
        AudioCodec codec = profile == null ? AudioCodec.AAC : profile.getAudioCodec();
        boolean webm = extension.equals(".webm");
        boolean mp4 = extension.equals(".mp4") || extension.equals(".m4v");

        if (webm)
        {
            codec = AudioCodec.OPUS;
        }
        else if (codec == AudioCodec.COPY || codec == AudioCodec.NONE || (mp4 && codec == AudioCodec.PCM_16) || (extension.equals(".mov") && codec == AudioCodec.OPUS))
        {
            codec = AudioCodec.AAC;
        }

        args.add("-c:a");
        args.add(codec.getFfmpegCodec());

        if (codec != AudioCodec.PCM_16)
        {
            int bitrate = profile == null ? 192 : profile.getAudioBitrate();

            if (bitrate <= 0)
            {
                bitrate = 320;
            }
            else if (codec == AudioCodec.AAC || codec == AudioCodec.MP3)
            {
                bitrate = Math.max(bitrate, 192);
            }

            args.add("-b:a");
            args.add(bitrate + "k");
        }

        if (codec == AudioCodec.OPUS && mp4)
        {
            args.add("-strict");
            args.add("-2");
        }

        return args;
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
